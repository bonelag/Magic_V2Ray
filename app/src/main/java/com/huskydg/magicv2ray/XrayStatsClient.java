package com.huskydg.magicv2ray;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Minimal plain-text HTTP/2 (h2c, prior knowledge) client for Xray's
 * {@code StatsService.QueryStats} endpoint plus an iptables TPROXY counter parser.
 * Loops only over loopback for live root traffic monitoring when {@code xraytun0} is absent.
 */
final class XrayStatsClient {

    static final String STATS_HOST = "127.17.1.3";
    static final int STATS_PORT = 18085;

    private static final String GRPC_PATH = "/xray.app.stats.command.StatsService/QueryStats";
    private static final int TIMEOUT_MS = 1200;
    private static final int MAX_FRAME = 1 << 20;
    private static final int WINDOW_SIZE = 1 << 20;
    private static final byte[] PREFACE = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] EMPTY_GRPC_REQ = new byte[]{0, 0, 0, 0, 0};

    private XrayStatsClient() {
    }

    /**
     * Queries Xray {@code StatsService.QueryStats} on {@code host:port} (loopback only).
     *
     * @return {@code {tx, rx}} summed across {@code inbound>>>*>>>traffic>>>{uplink,downlink}},
     * or {@code null} when the endpoint is unavailable or the response is invalid.
     */
    static long[] queryInboundTraffic(String host, int port) {
        if (host == null || host.isEmpty() || port < 1 || port > 65535) return null;
        try {
            InetAddress addr = InetAddress.getByName(host);
            if (!addr.isLoopbackAddress()) return null;
            try (Socket s = new Socket()) {
                s.setTcpNoDelay(true);
                s.connect(new InetSocketAddress(addr, port), TIMEOUT_MS);
                s.setSoTimeout(TIMEOUT_MS);
                InputStream in = s.getInputStream();
                OutputStream out = s.getOutputStream();

                String authority = host.indexOf(':') >= 0 ? ("[" + host + "]:" + port) : (host + ":" + port);
                ByteArrayOutputStream init = new ByteArrayOutputStream(256);
                init.write(PREFACE);
                byte[] settingsPl = new byte[6];
                settingsPl[0] = 0x00;
                settingsPl[1] = 0x04; // SETTINGS_INITIAL_WINDOW_SIZE
                putU32(settingsPl, 2, WINDOW_SIZE);
                writeFrame(init, 0x04, 0x00, 0, settingsPl);
                byte[] wu = new byte[4];
                putU32(wu, 0, WINDOW_SIZE);
                writeFrame(init, 0x08, 0x00, 0, wu);

                byte[] hdr = buildRequestHeaders(authority);
                writeFrame(init, 0x01, 0x04, 1, hdr); // HEADERS | END_HEADERS
                writeFrame(init, 0x00, 0x01, 1, EMPTY_GRPC_REQ); // DATA | END_STREAM
                out.write(init.toByteArray());
                out.flush();

                ByteArrayOutputStream body = new ByteArrayOutputStream(512);
                boolean endStream = false;
                boolean headersOpen = false;
                byte[] fh = new byte[9];
                while (!(endStream && !headersOpen)) {
                    readFully(in, fh, 0, 9);
                    int len = ((fh[0] & 0xFF) << 16) | ((fh[1] & 0xFF) << 8) | (fh[2] & 0xFF);
                    int type = fh[3] & 0xFF;
                    int flags = fh[4] & 0xFF;
                    int fsid = ((fh[5] & 0x7F) << 24) | ((fh[6] & 0xFF) << 16)
                            | ((fh[7] & 0xFF) << 8) | (fh[8] & 0xFF);
                    if (len < 0 || len > MAX_FRAME) return null;
                    byte[] pl = new byte[len];
                    if (len > 0) readFully(in, pl, 0, len);

                    ByteArrayOutputStream reply = null;
                    switch (type) {
                        case 0x04: // SETTINGS
                            if ((flags & 0x01) == 0) {
                                reply = new ByteArrayOutputStream(16);
                                writeFrame(reply, 0x04, 0x01, 0, new byte[0]);
                            }
                            break;
                        case 0x06: // PING
                            if ((flags & 0x01) == 0 && len == 8) {
                                reply = new ByteArrayOutputStream(24);
                                writeFrame(reply, 0x06, 0x01, 0, pl);
                            }
                            break;
                        case 0x07: // GOAWAY
                            return null;
                        case 0x03: // RST_STREAM
                            if (fsid == 1) return null;
                            break;
                        case 0x00: // DATA
                            if (len > 0) {
                                reply = new ByteArrayOutputStream(32);
                                byte[] win = new byte[4];
                                putU32(win, 0, len);
                                writeFrame(reply, 0x08, 0x00, 0, win);
                                if (fsid == 1) writeFrame(reply, 0x08, 0x00, 1, win);
                            }
                            if (fsid != 1) break;
                            int off = 0;
                            int end = len;
                            if ((flags & 0x08) != 0) { // PADDED
                                if (len == 0) return null;
                                int pad = pl[0] & 0xFF;
                                off = 1;
                                end = len - pad;
                                if (end < off) return null;
                            }
                            if (end > off) body.write(pl, off, end - off);
                            if ((flags & 0x01) != 0) endStream = true;
                            break;
                        case 0x01: // HEADERS
                        case 0x09: // CONTINUATION
                            if (fsid != 1) break;
                            if (type == 0x01 && (flags & 0x01) != 0) endStream = true;
                            headersOpen = (flags & 0x04) == 0;
                            break;
                        default:
                            break;
                    }
                    if (reply != null && reply.size() > 0) {
                        out.write(reply.toByteArray());
                        out.flush();
                    }
                }
                return parseQueryStatsGrpcBody(body.toByteArray());
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Parses concatenated {@code iptables -t mangle -L XRAY_TP_PRE -v -n -x}, {@code XRAY_TP_HS},
     * and {@code ip6tables} outputs. Returns {@code null} when {@code Chain XRAY_TP_PRE} is absent.
     */
    static long[] parseTproxyIptablesCounters(String dump) {
        if (dump == null || dump.isEmpty()) return null;
        boolean seenPre = false;
        String chain = "";
        long tx = 0L;
        long rx = 0L;
        String[] lines = dump.split("\\r?\\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("Chain XRAY_TP_PRE")) {
                seenPre = true;
                chain = "PRE";
                continue;
            }
            if (line.startsWith("Chain XRAY_TP_HS")) {
                chain = "HS";
                continue;
            }
            if (line.startsWith("Chain ") || line.startsWith("---")) {
                chain = "";
                continue;
            }
            if (chain.isEmpty()) continue;
            String[] cols = line.split("\\s+");
            if (cols.length < 6 || !isDigits(cols[0]) || !isDigits(cols[1])) continue;
            long bytes;
            try {
                bytes = Long.parseLong(cols[1]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (bytes < 0L) continue;
            String target = cols[2];
            if ("TPROXY".equals(target)) {
                tx += bytes;
            } else if ("PRE".equals(chain) && "RETURN".equals(target) && inIsLo(cols)) {
                rx += bytes;
            }
        }
        return seenPre ? new long[]{tx, rx} : null;
    }

    private static boolean inIsLo(String[] cols) {
        // iptables prints an "opt" column ("--" or "-f") at cols[4] and "in" at cols[5];
        // ip6tables omits "opt" so "in" is cols[4].
        if (cols.length > 5 && ("--".equals(cols[4]) || "-f".equals(cols[4]))) {
            return "lo".equals(cols[5]);
        }
        return "lo".equals(cols[4]);
    }

    private static boolean isDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static byte[] buildRequestHeaders(String authority) throws IOException {
        ByteArrayOutputStream hdr = new ByteArrayOutputStream(160);
        hdr.write(0x83); // :method POST
        hdr.write(0x86); // :scheme http
        hpackLit(hdr, 0x04, null, GRPC_PATH);
        hpackLit(hdr, 0x01, null, authority);
        hpackLit(hdr, 0x00, "content-type", "application/grpc");
        hpackLit(hdr, 0x00, "te", "trailers");
        return hdr.toByteArray();
    }

    private static void hpackLit(ByteArrayOutputStream o, int nameIdx, String name, String value) throws IOException {
        if (nameIdx != 0) {
            o.write(nameIdx);
        } else {
            byte[] nb = name.getBytes(StandardCharsets.US_ASCII);
            o.write(0x00);
            o.write(nb.length);
            o.write(nb);
        }
        byte[] vb = value.getBytes(StandardCharsets.US_ASCII);
        o.write(vb.length);
        o.write(vb);
    }

    private static void writeFrame(ByteArrayOutputStream o, int type, int flags, int sid, byte[] payload)
            throws IOException {
        int len = payload.length;
        o.write((len >> 16) & 0xFF);
        o.write((len >> 8) & 0xFF);
        o.write(len & 0xFF);
        o.write(type & 0xFF);
        o.write(flags & 0xFF);
        o.write((sid >> 24) & 0x7F);
        o.write((sid >> 16) & 0xFF);
        o.write((sid >> 8) & 0xFF);
        o.write(sid & 0xFF);
        if (len > 0) o.write(payload);
    }

    private static void putU32(byte[] buf, int off, int val) {
        buf[off] = (byte) ((val >> 24) & 0xFF);
        buf[off + 1] = (byte) ((val >> 16) & 0xFF);
        buf[off + 2] = (byte) ((val >> 8) & 0xFF);
        buf[off + 3] = (byte) (val & 0xFF);
    }

    private static void readFully(InputStream in, byte[] buf, int off, int len) throws IOException {
        int got = 0;
        while (got < len) {
            int n = in.read(buf, off + got, len - got);
            if (n < 0) throw new EOFException("unexpected eof");
            got += n;
        }
    }

    private static long[] parseQueryStatsGrpcBody(byte[] body) {
        if (body == null || body.length < 5 || body[0] != 0) return null;
        long mlen = ((long) (body[1] & 0xFF) << 24)
                | ((long) (body[2] & 0xFF) << 16)
                | ((long) (body[3] & 0xFF) << 8)
                | (long) (body[4] & 0xFF);
        if (mlen < 0 || mlen > body.length - 5) return null;

        final long[] totals = new long[]{0L, 0L};
        int start = 5;
        int end = start + (int) mlen;
        int[] pos = new int[]{start};
        while (pos[0] < end) {
            long key = readVarint(body, pos, end);
            if (key < 0) return null;
            int field = (int) (key >>> 3);
            int wt = (int) (key & 7);
            if (wt == 2) {
                long subLen = readVarint(body, pos, end);
                if (subLen < 0 || subLen > end - pos[0]) return null;
                int subStart = pos[0];
                int subEnd = subStart + (int) subLen;
                pos[0] = subEnd;
                if (field == 1) {
                    if (!parseStatEntry(body, subStart, subEnd, totals)) return null;
                }
            } else if (!skipField(body, pos, end, wt)) {
                return null;
            }
        }
        return totals;
    }

    private static boolean parseStatEntry(byte[] buf, int start, int end, long[] totals) {
        String name = "";
        long value = 0L;
        int[] pos = new int[]{start};
        while (pos[0] < end) {
            long key = readVarint(buf, pos, end);
            if (key < 0) return false;
            int field = (int) (key >>> 3);
            int wt = (int) (key & 7);
            if (field == 1 && wt == 2) {
                long sl = readVarint(buf, pos, end);
                if (sl < 0 || sl > end - pos[0]) return false;
                name = new String(buf, pos[0], (int) sl, StandardCharsets.UTF_8);
                pos[0] += (int) sl;
            } else if (field == 2 && wt == 0) {
                long v = readVarint(buf, pos, end);
                if (v == Long.MIN_VALUE && pos[0] > end) return false;
                value = v;
            } else if (!skipField(buf, pos, end, wt)) {
                return false;
            }
        }
        if (name.startsWith("inbound>>>") && !name.startsWith("inbound>>>api>>>") && value >= 0L) {
            if (name.endsWith(">>>traffic>>>uplink")) totals[0] += value;
            else if (name.endsWith(">>>traffic>>>downlink")) totals[1] += value;
        }
        return true;
    }

    private static boolean skipField(byte[] buf, int[] pos, int end, int wt) {
        switch (wt) {
            case 0:
                return readVarintValid(buf, pos, end);
            case 1:
                if (end - pos[0] < 8) return false;
                pos[0] += 8;
                return true;
            case 2:
                long l = readVarint(buf, pos, end);
                if (l < 0 || l > end - pos[0]) return false;
                pos[0] += (int) l;
                return true;
            case 5:
                if (end - pos[0] < 4) return false;
                pos[0] += 4;
                return true;
            default:
                return false;
        }
    }

    private static long readVarint(byte[] buf, int[] pos, int end) {
        long val = 0L;
        for (int shift = 0; shift < 64; shift += 7) {
            if (pos[0] >= end) return -1L;
            int b = buf[pos[0]++] & 0xFF;
            val |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return val;
        }
        return -1L;
    }

    private static boolean readVarintValid(byte[] buf, int[] pos, int end) {
        for (int shift = 0; shift < 64; shift += 7) {
            if (pos[0] >= end) return false;
            int b = buf[pos[0]++] & 0xFF;
            if ((b & 0x80) == 0) return true;
        }
        return false;
    }
}
