package com.huskydg.magicv2ray;

import android.content.Context;
import android.os.SystemClock;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Persistent daily/weekly/monthly traffic history store backed by atomic JSON storage.
 * Both {@link TrafficMeter} and the UI traffic pollers report samples using unified source IDs so
 * deltas are deduplicated via a single watermark and never double-counted.
 */
public final class TrafficHistoryStore {

    public static final int PERIOD_TODAY = 0;
    public static final int PERIOD_WEEK = 1;
    public static final int PERIOD_MONTH = 2;

    private static final String FILE_NAME = "traffic_history_v1.json";
    private static final String TMP_NAME = "traffic_history_v1.json.tmp";
    private static final int MAX_KEEP_DAYS = 95;
    private static final long FLUSH_INTERVAL_MS = 8_000L;
    private static final long MAX_DELTA_BYTES = 50L * 1024L * 1024L * 1024L;

    public static final class DayEntry {
        public final String dateKey;
        public final String dayLabel;
        public final long downBytes;
        public final long upBytes;
        public final boolean isToday;

        DayEntry(String dateKey, String dayLabel, long downBytes, long upBytes, boolean isToday) {
            this.dateKey = dateKey;
            this.dayLabel = dayLabel;
            this.downBytes = downBytes;
            this.upBytes = upBytes;
            this.isToday = isToday;
        }

        public long totalBytes() {
            return downBytes + upBytes;
        }
    }

    public static final class PeriodSnapshot {
        public final int period;
        public final long totalDown;
        public final long totalUp;
        public final List<DayEntry> days;
        public final long peakBytes;
        public final String peakDayLabel;

        PeriodSnapshot(int period, long totalDown, long totalUp, List<DayEntry> days,
                       long peakBytes, String peakDayLabel) {
            this.period = period;
            this.totalDown = totalDown;
            this.totalUp = totalUp;
            this.days = days;
            this.peakBytes = peakBytes;
            this.peakDayLabel = peakDayLabel;
        }
    }

    private static final class Bucket {
        long down;
        long up;
    }

    private static final Map<String, Bucket> days = new LinkedHashMap<>();
    private static boolean loaded;
    private static boolean loadedHasWm;
    private static boolean dirty;
    private static String wmSource = "";
    private static String savedWmSource = "";
    private static long wmTx = -1L;
    private static long wmRx = -1L;
    private static long lastFlushMs;

    private TrafficHistoryStore() {
    }

    /** Records a cumulative raw sample (tx = upload, rx = download) from a canonical source ID. */
    public static synchronized void recordSample(Context ctx, String source, long rawTx, long rawRx) {
        if (ctx == null || source == null || source.isEmpty() || rawTx < 0L || rawRx < 0L) return;
        Context app = appCtx(ctx);
        ensureLoadedLocked(app);

        long deltaUp = 0L;
        long deltaDown = 0L;
        if (source.equals(wmSource) && wmTx >= 0L && wmRx >= 0L) {
            if (rawTx < wmTx || rawRx < wmRx) {
                deltaUp = rawTx;
                deltaDown = rawRx;
            } else {
                deltaUp = rawTx - wmTx;
                deltaDown = rawRx - wmRx;
            }
        } else if (!loadedHasWm && days.isEmpty() && wmSource.isEmpty() && source.startsWith("root:")) {
            deltaUp = rawTx;
            deltaDown = rawRx;
        } else if (wmSource.isEmpty() && source.startsWith("root:")
                && rawTx <= 512L * 1024L && rawRx <= 512L * 1024L) {
            deltaUp = rawTx;
            deltaDown = rawRx;
        }

        wmSource = source;
        wmTx = rawTx;
        wmRx = rawRx;
        loadedHasWm = true;

        if (deltaUp > 0L || deltaDown > 0L) {
            if (deltaUp <= MAX_DELTA_BYTES && deltaDown <= MAX_DELTA_BYTES) {
                String today = formatDate(Calendar.getInstance());
                Bucket b = days.get(today);
                if (b == null) {
                    b = new Bucket();
                    days.put(today, b);
                    pruneOldDaysLocked();
                }
                b.down += deltaDown;
                b.up += deltaUp;
                dirty = true;
            }
        }

        long nowMs = SystemClock.elapsedRealtime();
        boolean sourceChanged = !wmSource.equals(savedWmSource);
        if ((dirty || sourceChanged) && (nowMs - lastFlushMs >= FLUSH_INTERVAL_MS || lastFlushMs == 0L)) {
            saveLocked(app);
        }
    }

    /** Flushes pending traffic history to disk immediately. */
    public static synchronized void flushNow(Context ctx) {
        if (ctx == null || !loaded) return;
        if (dirty || !wmSource.equals(savedWmSource)) {
            saveLocked(appCtx(ctx));
        }
    }

    /** Flushes pending totals and resets session watermark when the proxy stops. */
    public static synchronized void resetWatermark(Context ctx) {
        if (ctx == null) return;
        Context app = appCtx(ctx);
        ensureLoadedLocked(app);
        if (wmSource.isEmpty() && wmTx < 0L && wmRx < 0L && !dirty) return;
        wmSource = "";
        wmTx = -1L;
        wmRx = -1L;
        loadedHasWm = false;
        dirty = true;
        saveLocked(app);
    }

    /** Clears stored daily history while preserving active session watermarks to prevent re-counting. */
    public static synchronized void clear(Context ctx) {
        if (ctx == null) return;
        Context app = appCtx(ctx);
        ensureLoadedLocked(app);
        days.clear();
        dirty = true;
        saveLocked(app);
    }

    /** Builds a snapshot for Today (0), This Week (1), or This Month (2). */
    public static synchronized PeriodSnapshot snapshot(Context ctx, int period) {
        if (ctx != null) {
            ensureLoadedLocked(appCtx(ctx));
        }
        Calendar todayCal = Calendar.getInstance();
        String todayKey = formatDate(todayCal);
        String todayDayLabel = String.valueOf(todayCal.get(Calendar.DAY_OF_MONTH));

        List<DayEntry> entries = new ArrayList<>();
        if (period == PERIOD_WEEK) {
            Calendar cur = (Calendar) todayCal.clone();
            cur.setFirstDayOfWeek(Calendar.MONDAY);
            int dow = cur.get(Calendar.DAY_OF_WEEK);
            int offset = (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);
            cur.add(Calendar.DAY_OF_MONTH, -offset);
            for (int i = 0; i < 7; i++) {
                String key = formatDate(cur);
                String label = String.valueOf(cur.get(Calendar.DAY_OF_MONTH));
                Bucket b = days.get(key);
                entries.add(new DayEntry(key, label, b != null ? b.down : 0L, b != null ? b.up : 0L, key.equals(todayKey)));
                cur.add(Calendar.DAY_OF_MONTH, 1);
            }
        } else if (period == PERIOD_MONTH) {
            int maxDay = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH);
            Calendar cur = (Calendar) todayCal.clone();
            cur.set(Calendar.DAY_OF_MONTH, 1);
            for (int d = 1; d <= maxDay; d++) {
                String key = formatDate(cur);
                String label = String.valueOf(d);
                Bucket b = days.get(key);
                entries.add(new DayEntry(key, label, b != null ? b.down : 0L, b != null ? b.up : 0L, key.equals(todayKey)));
                cur.add(Calendar.DAY_OF_MONTH, 1);
            }
        } else {
            Bucket b = days.get(todayKey);
            entries.add(new DayEntry(todayKey, todayDayLabel, b != null ? b.down : 0L, b != null ? b.up : 0L, true));
        }

        long totalDown = 0L;
        long totalUp = 0L;
        long peakBytes = 0L;
        String peakDayLabel = todayDayLabel;
        for (DayEntry e : entries) {
            totalDown += e.downBytes;
            totalUp += e.upBytes;
            long sum = e.totalBytes();
            if (sum > peakBytes) {
                peakBytes = sum;
                peakDayLabel = e.dayLabel;
            }
        }
        return new PeriodSnapshot(period, totalDown, totalUp, Collections.unmodifiableList(entries), peakBytes, peakDayLabel);
    }

    private static Context appCtx(Context ctx) {
        Context app = ctx.getApplicationContext();
        return app != null ? app : ctx;
    }

    private static void ensureLoadedLocked(Context app) {
        if (loaded) return;
        loaded = true;
        File f = new File(app.getFilesDir(), FILE_NAME);
        if (!f.isFile()) return;
        try {
            String raw = readUtf8(f);
            if (raw.isEmpty()) return;
            JSONObject root = new JSONObject(raw);
            JSONObject dObj = root.optJSONObject("days");
            if (dObj != null) {
                Iterator<String> it = dObj.keys();
                while (it.hasNext()) {
                    String key = it.next();
                    if (key == null || key.length() != 10) continue;
                    JSONObject entry = dObj.optJSONObject(key);
                    if (entry == null) continue;
                    long down = Math.max(0L, entry.optLong("down", 0L));
                    long up = Math.max(0L, entry.optLong("up", 0L));
                    Bucket b = new Bucket();
                    b.down = down;
                    b.up = up;
                    days.put(key, b);
                }
            }
            String src = root.optString("wmSource", "");
            long tx = root.optLong("wmTx", -1L);
            long rx = root.optLong("wmRx", -1L);
            if (!src.isEmpty() && tx >= 0L && rx >= 0L) {
                wmSource = src;
                savedWmSource = src;
                wmTx = tx;
                wmRx = rx;
                loadedHasWm = true;
            }
            pruneOldDaysLocked();
        } catch (Exception ignored) {
        }
    }

    private static void saveLocked(Context app) {
        try {
            JSONObject root = new JSONObject();
            JSONObject dObj = new JSONObject();
            for (Map.Entry<String, Bucket> e : days.entrySet()) {
                Bucket b = e.getValue();
                if (b.down <= 0L && b.up <= 0L) continue;
                JSONObject item = new JSONObject();
                item.put("down", b.down);
                item.put("up", b.up);
                dObj.put(e.getKey(), item);
            }
            root.put("days", dObj);
            if (!wmSource.isEmpty() && wmTx >= 0L && wmRx >= 0L) {
                root.put("wmSource", wmSource);
                root.put("wmTx", wmTx);
                root.put("wmRx", wmRx);
            }
            File dir = app.getFilesDir();
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, TMP_NAME);
            File dst = new File(dir, FILE_NAME);
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(bytes);
                fos.getFD().sync();
            }
            if (!tmp.renameTo(dst)) {
                if (dst.exists()) dst.delete();
                tmp.renameTo(dst);
            }
            savedWmSource = wmSource;
            dirty = false;
            lastFlushMs = SystemClock.elapsedRealtime();
        } catch (Exception ignored) {
        }
    }

    private static void pruneOldDaysLocked() {
        Calendar cutoff = Calendar.getInstance();
        cutoff.add(Calendar.DAY_OF_MONTH, -MAX_KEEP_DAYS);
        String cutoffKey = formatDate(cutoff);
        Iterator<String> it = days.keySet().iterator();
        while (it.hasNext()) {
            String key = it.next();
            if (key.compareTo(cutoffKey) < 0) {
                it.remove();
            }
        }
    }

    private static String formatDate(Calendar c) {
        return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH)
        );
    }

    private static String readUtf8(File f) throws IOException {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }
}
