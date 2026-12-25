(function (g) {
    'use strict';

    g.setSocksEndpointNative = function (addr, port) {
        if (addr && typeof port === 'number') {
            SOCKS_TEST_ADDR = String(addr);
            SOCKS_TEST_PORT = port;
        }
    };

    function _normFM(v) {
        if (!v) return '';
        try { return JSON.stringify(typeof v === 'string' ? JSON.parse(v) : v); }
        catch (e) { return typeof v === 'string' ? v : ''; }
    }

    function _cyrb53(str) {
        var h1 = 0xdeadbeef, h2 = 0x41c6ce57;
        for (var i = 0; i < str.length; i++) {
            var c = str.charCodeAt(i);
            h1 = Math.imul(h1 ^ c, 2654435761);
            h2 = Math.imul(h2 ^ c, 1597334677);
        }
        h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
        h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
        return 4294967296 * (2097151 & h2) + (h1 >>> 0);
    }

    function _stripMark255(o) {
        if (!o || typeof o !== 'object') return 0;
        var n = 0;
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) n += _stripMark255(o[i]); return n; }
        if (o.sockopt && typeof o.sockopt === 'object' && o.sockopt.mark === 255) { delete o.sockopt.mark; n++; }
        var keys = Object.keys(o);
        for (var j = 0; j < keys.length; j++) n += _stripMark255(o[keys[j]]);
        return n;
    }

    function _stripSockoptMarks(o) {
        if (Array.isArray(o)) { for (var i = 0; i < o.length; i++) _stripSockoptMarks(o[i]); return; }
        if (!o || typeof o !== 'object') return;
        if (o.sockopt && typeof o.sockopt === 'object') delete o.sockopt.mark;
        var keys = Object.keys(o);
        for (var j = 0; j < keys.length; j++) _stripSockoptMarks(o[keys[j]]);
    }

    g.mvDropMark255Text = function (text) {
        try {
            var o = JSON.parse(text);
            return _stripMark255(o) ? JSON.stringify(o, null, 2) : text;
        } catch (e) { return text; }
    };

    g.mvParseProxyUri = function (uri) {
        try {
            uri = String(uri || '').trim();
            uri = normalizeUriIPv6Host(uri);
            var pm = /^([^:]+):\/\//.exec(uri);
            if (!pm) return null;
            var proto = pm[1].toLowerCase();
            var allowed = ['vless', 'vmess', 'trojan', 'ss', 'shadowsocks', 'wireguard', 'wg', 'hysteria2', 'hy2', 'masque', 'socks', 'socks5', 'http'];
            if (allowed.indexOf(proto) < 0) return null;

            if (proto === 'vmess') {
                var b64 = uri.substring(8).split('#')[0].trim();
                var name = 'Unnamed Node';
                var hi = uri.lastIndexOf('#');
                if (hi !== -1) { try { name = decodeURIComponent(uri.substring(hi + 1)).trim(); } catch (e) {} }
                var c = JSON.parse(decodeBase64(b64));
                if (!c.add || !c.port || !c.id) return null;
                if (c.ps) name = c.ps;
                return { name: String(name), protocol: 'vmess', address: String(c.add), port: String(c.port), uuid: String(c.id), security: String(c.tls || 'none'), rawUri: uri };
            }
            if (proto === 'ss' || proto === 'shadowsocks') {
                var rem = uri.substring(uri.indexOf('://') + 3);
                var nm = 'Unnamed Node';
                var hidx = rem.indexOf('#');
                if (hidx >= 0) { try { nm = decodeURIComponent(rem.substring(hidx + 1)).trim(); } catch (e) {} rem = rem.substring(0, hidx); }
                var qi = rem.indexOf('?');
                if (qi >= 0) rem = rem.substring(0, qi);
                var method = 'aes-256-gcm', pass = '', addr = '', port = '8388';
                var at = rem.lastIndexOf('@');
                if (at >= 0) {
                    var up = rem.substring(0, at), hp = rem.substring(at + 1);
                    var dec = tryDecodeBase64(up);
                    if (dec && dec.indexOf(':') >= 0) {
                        var ci = dec.indexOf(':'); method = dec.substring(0, ci); pass = dec.substring(ci + 1);
                    } else if (up.indexOf(':') >= 0) {
                        var ci2 = up.indexOf(':'); method = decodeURIComponent(up.substring(0, ci2)); pass = decodeURIComponent(up.substring(ci2 + 1));
                    }
                    var lc = hp.lastIndexOf(':');
                    if (lc >= 0) { addr = unwrapIPv6(hp.substring(0, lc)); port = hp.substring(lc + 1); }
                } else {
                    var dec2 = tryDecodeBase64(rem);
                    if (dec2) {
                        var at2 = dec2.lastIndexOf('@');
                        if (at2 >= 0) {
                            var u2 = dec2.substring(0, at2), h2 = dec2.substring(at2 + 1);
                            var ci3 = u2.indexOf(':');
                            if (ci3 >= 0) { method = u2.substring(0, ci3); pass = u2.substring(ci3 + 1); }
                            var lc2 = h2.lastIndexOf(':');
                            if (lc2 >= 0) { addr = unwrapIPv6(h2.substring(0, lc2)); port = h2.substring(lc2 + 1); }
                        }
                    }
                }
                if (!addr) return null;
                return { name: nm || 'Shadowsocks', protocol: 'shadowsocks', address: addr, port: port || '8388', uuid: pass, security: method, rawUri: uri };
            }
            if (proto === 'wireguard' || proto === 'wg') {
                var wu = new URL(uri.replace(/^(wg|wireguard):\/\//i, 'https://'));
                var wname = wu.hash ? decodeURIComponent(wu.hash.substring(1)) : 'WireGuard';
                return { name: wname || 'WireGuard', protocol: 'wireguard', address: unwrapIPv6(wu.hostname), port: wu.port || '443', uuid: wu.username ? decodeURIComponent(wu.username) : '', security: 'none', rawUri: uri };
            }
            if (proto === 'hysteria2' || proto === 'hy2') {
                var hu = new URL(uri.replace(/^(hy2|hysteria2):\/\//i, 'https://'));
                var hname = hu.hash ? decodeURIComponent(hu.hash.substring(1)) : 'Hysteria2';
                return { name: hname || 'Hysteria2', protocol: 'hysteria2', address: unwrapIPv6(hu.hostname), port: hu.port || '443', uuid: hu.username ? decodeURIComponent(hu.username) : '', security: 'tls', rawUri: uri };
            }
            if (proto === 'masque') {
                var mu = new URL(uri.replace(/^masque:\/\//i, 'https://'));
                var mname = mu.hash ? decodeURIComponent(mu.hash.substring(1)) : 'MASQUE';
                return { name: mname || 'MASQUE', protocol: 'masque', address: unwrapIPv6(mu.hostname), port: mu.port || '443', uuid: '', security: 'tls', rawUri: uri };
            }
            if (proto === 'socks' || proto === 'socks5') {
                var su = new URL(uri.replace(/^(socks5|socks):\/\//i, 'https://'));
                var sname = su.hash ? decodeURIComponent(su.hash.substring(1)) : 'SOCKS';
                return { name: sname || 'SOCKS', protocol: 'socks', address: unwrapIPv6(su.hostname), port: su.port || '1080', uuid: su.username ? decodeURIComponent(su.username) : '', security: 'none', rawUri: uri };
            }
            if (proto === 'http') {
                var pu = new URL(uri);
                var pname = pu.hash ? decodeURIComponent(pu.hash.substring(1)) : 'HTTP Proxy';
                return { name: pname || 'HTTP Proxy', protocol: 'http', address: unwrapIPv6(pu.hostname), port: pu.port || '8080', uuid: pu.username ? decodeURIComponent(pu.username) : '', security: 'none', rawUri: uri };
            }
            var rem2 = uri.substring(proto.length + 3), n2 = 'Unnamed Node';
            var h2i = rem2.indexOf('#');
            if (h2i !== -1) { try { n2 = decodeURIComponent(rem2.substring(h2i + 1)).trim(); } catch (e) {} rem2 = rem2.substring(0, h2i); }
            var atI = rem2.lastIndexOf('@');
            if (atI === -1) return null;
            var id2 = decodeURIComponent(rem2.substring(0, atI)), hap = rem2.substring(atI + 1);
            var hb = hap.split('?')[0], ad2 = hb, pt2 = '443';
            if (hb.charAt(0) === '[') {
                var be = hb.indexOf(']');
                ad2 = unwrapIPv6(hb.substring(0, be + 1));
                if (hb.charAt(be + 1) === ':') pt2 = hb.substring(be + 2);
            } else if (hb.indexOf(':') >= 0) {
                var lcol = hb.lastIndexOf(':');
                ad2 = hb.substring(0, lcol); pt2 = hb.substring(lcol + 1);
            }
            var sec = 'none';
            var sm = /[?&]security=([^&]+)/.exec(hap);
            if (sm) sec = sm[1];
            return { name: n2 || 'Unnamed Node', protocol: proto, address: ad2, port: pt2 || '443', uuid: id2, security: sec, rawUri: uri };
        } catch (e) {
            return null;
        }
    };

    g.mvExtractUris = function (text) {
        var uris = [];
        var lines = String(text || '').split(/\r?\n/);
        for (var i = 0; i < lines.length; i++) {
            var line = lines[i].trim();
            if (!line) continue;
            if (line.charAt(0) === '{' && line.charAt(line.length - 1) === '}') {
                try {
                    var conv = convert_outbound_to_uri(JSON.parse(line));
                    if (conv && conv.indexOf('Error:') !== 0) uris.push(conv);
                } catch (e) {}
            } else if (line.indexOf('://') < 0 && /^[A-Za-z0-9+/=_-]+$/.test(line)) {
                var dec = tryDecodeBase64(line);
                if (dec && dec.indexOf('://') >= 0) {
                    uris = uris.concat(JSON.parse(g.mvExtractUris(dec)));
                }
            } else if (/^(vmess|vless|trojan|ss|shadowsocks|wireguard|wg|hysteria2|hy2|masque|socks|socks5|http):\/\//i.test(line)) {
                uris.push(line);
            }
        }
        return JSON.stringify(uris);
    };

    g.mvBuildNodeKey = function (node) {
        if (node.protocol === 'vmess') {
            try {
                var b64 = (node.rawUri || '').substring(8).split('#')[0].trim();
                var obj = JSON.parse(decodeBase64(b64));
                delete obj.ps;
                return 'vmess|' + JSON.stringify(obj, Object.keys(obj).sort());
            } catch (e) {
                return [node.protocol, node.address, node.port, node.uuid, node.security].join('|');
            }
        }
        var rawNoFrag = String(node.rawUri || '').replace(/#.*$/, '');
        return [node.protocol || '', node.address || '', node.port || '', node.uuid || '', node.security || '', rawNoFrag].join('|');
    };

    g.mvHashNodeId = function (nodeJson, takenJson) {
        var node = JSON.parse(nodeJson);
        var taken = new Set(JSON.parse(takenJson || '[]'));
        var base = 'h_' + _cyrb53(g.mvBuildNodeKey(node)).toString(36);
        var id = base, i = 2;
        while (taken.has(id)) id = base + '-' + (i++);
        return id;
    };

    g.mvParseUriBatch = function (text, takenIdsJson) {
        var uris = JSON.parse(g.mvExtractUris(text));
        var taken = new Set(JSON.parse(takenIdsJson || '[]'));
        var out = [];
        for (var i = 0; i < uris.length; i++) {
            var n = g.mvParseProxyUri(uris[i]);
            if (!n) continue;
            n.key = g.mvBuildNodeKey(n);
            var base = 'h_' + _cyrb53(n.key).toString(36);
            var id = base, idx = 2;
            while (taken.has(id)) id = base + '-' + (idx++);
            taken.add(id);
            n.id = id;
            out.push(n);
        }
        return JSON.stringify(out);
    };

    g.mvCompileXray = function (rawUri, settingsJson, extraGenJson, isNonRoot) {
        var hadHosts = Object.prototype.hasOwnProperty.call(g, 'hostsFileText');
        var prevHosts = g.hostsFileText;
        try {
            var rawSettings = JSON.parse(settingsJson || '{}');
            var extraGen = JSON.parse(extraGenJson || '{}');
            if (extraGen && typeof extraGen._hostsText === 'string') {
                g.hostsFileText = extraGen._hostsText;
                delete extraGen._hostsText;
            }
            var baseDns = rawSettings && rawSettings.localDns
                ? applyDnsPreset(Object.assign({}, rawSettings))
                : applyDnsPreset(Object.assign({}, rawSettings, DNS_SETTINGS_DEFAULTS));
            var effSettings = Object.assign({}, baseDns, extraGen || {});
            var uStr = String(rawUri || '').trim();
            var rawOut = /^chain:\/\//i.test(uStr)
                ? convert_chain_hops_to_xray_json(parseChainHops(uStr), effSettings, !!isNonRoot)
                : convert_uri_to_xray_json(uStr, effSettings, !!isNonRoot);
            var cfg = typeof rawOut === 'string' ? JSON.parse(rawOut) : rawOut;
            if (!cfg || cfg.error) {
                return JSON.stringify({ ok: false, error: (cfg && cfg.error) || 'unknown error' });
            }
            if (!Array.isArray(cfg.outbounds) || cfg.outbounds.length === 0) {
                return JSON.stringify({ ok: false, error: 'generated config has no outbounds' });
            }
            _stripMark255(cfg);
            return JSON.stringify({ ok: true, config: JSON.stringify(cfg) });
        } catch (e) {
            return JSON.stringify({ ok: false, error: e && e.message ? e.message : String(e) });
        } finally {
            if (hadHosts) g.hostsFileText = prevHosts;
            else delete g.hostsFileText;
        }
    };

    g.mvMergeExternalSettings = function (baseSettingsJson, overridesJson) {
        var base = JSON.parse(baseSettingsJson || '{}');
        var ov = JSON.parse(overridesJson || '{}');
        var m = JSON.parse(JSON.stringify(base));
        if (ov.traffic && typeof ov.traffic === 'object') {
            var dnsKeys = ['foreignDns', 'directDns', 'directDnsDomains', 'dnsOutboundDomain'];
            var hasDnsOv = dnsKeys.some(function (k) { return Object.prototype.hasOwnProperty.call(ov.traffic, k); });
            if (hasDnsOv) {
                var seed = (m && m.localDns) ? Object.assign({}, m) : Object.assign({}, m, DNS_SETTINGS_DEFAULTS);
                Object.assign(m, applyDnsPreset(seed), { dnsPreset: 'custom' });
            }
            Object.assign(m, ov.traffic);
        }
        if (ov.network && typeof ov.network === 'object') {
            var netKeys = Object.keys(ov.network);
            for (var i = 0; i < netKeys.length; i++) {
                var nk = netKeys[i];
                if (nk === 'bypassIfaces') continue;
                m[nk] = ov.network[nk];
            }
        }
        if (ov.exclude && typeof ov.exclude === 'object') {
            m.excludeApps = ov.exclude.enabled !== false;
        }
        if (ov.routing && typeof ov.routing === 'object') {
            if (ov.routing.domainStrategy) m.domainStrategy = ov.routing.domainStrategy;
            if (Array.isArray(ov.routing.rules)) {
                var curRules = Array.isArray(m.routingRules) ? m.routingRules : [];
                m.routingRules = ov.routing.mode === 'prepend' ? ov.routing.rules.concat(curRules) : ov.routing.rules;
            }
            if (Array.isArray(ov.routing.outbounds) && ov.routing.outbounds.length) {
                m.extOutbounds = {};
                for (var j = 0; j < ov.routing.outbounds.length; j++) {
                    var ob = ov.routing.outbounds[j];
                    if (ob && ob.name && ob.uri) m.extOutbounds[ob.name] = ob.uri;
                }
            }
        }
        return JSON.stringify(m);
    };

    g.mvMergeExternalHosts = function (baseHostsText, overridesJson) {
        var ov = JSON.parse(overridesJson || '{}');
        if (!ov.hosts || !ov.hosts.entries || typeof ov.hosts.entries !== 'object') return 'null';
        var entries = [];
        var doms = Object.keys(ov.hosts.entries);
        for (var i = 0; i < doms.length; i++) {
            var dom = doms[i];
            var v = ov.hosts.entries[dom];
            entries.push({ domain: dom, ips: Array.isArray(v) ? v : [v] });
        }
        if (ov.hosts.mode !== 'merge') {
            return JSON.stringify(serializeHostsFile(entries));
        }
        var lines = [];
        for (var j = 0; j < entries.length; j++) {
            var e = entries[j];
            for (var k = 0; k < e.ips.length; k++) {
                lines.push(e.ips[k] + '\t' + e.domain);
            }
        }
        var base = baseHostsText || serializeHostsFile([]);
        var merged = base.replace(/\n*$/, '\n') + lines.join('\n') + (lines.length ? '\n' : '');
        return JSON.stringify(merged);
    };

    g.mvBuildProbeConfig = function (baseCfgStr, slot, mode, probeUrl, isNonRoot, defaultHostsOnly) {
        try {
            var testIp = '127.17.1.' + (10 + slot);
            var testPort = 21000 + slot;
            var cfg = JSON.parse(baseCfgStr);
            if (cfg.error) return JSON.stringify({ ok: false, error: cfg.error });
            delete cfg.stats;
            delete cfg.policy;
            if (mode === 'obs') {
                cfg.inbounds = [];
                cfg.api = { tag: 'api', listen: testIp + ':' + testPort, services: ['ObservatoryService'] };
                cfg.observatory = {
                    subjectSelector: ['proxy'],
                    probeUrl: probeUrl || 'https://www.gstatic.com/generate_204',
                    probeInterval: '60s',
                    enableConcurrency: true
                };
                delete cfg.burstObservatory;
            } else {
                delete cfg.api;
                cfg.inbounds = [{
                    tag: 'socks-test-in',
                    port: testPort,
                    listen: testIp,
                    protocol: 'socks',
                    settings: { auth: 'noauth', udp: true }
                }];
            }
            if (defaultHostsOnly !== false && cfg.dns && typeof cfg.dns === 'object') {
                cfg.dns.hosts = Object.assign({}, DEFAULT_DNS_HOSTS);
            }
            if (isNonRoot) _stripSockoptMarks(cfg);
            return JSON.stringify({ ok: true, ip: testIp, port: testPort, config: JSON.stringify(cfg) });
        } catch (e) {
            return JSON.stringify({ ok: false, error: e && e.message ? e.message : String(e) });
        }
    };

    g.mvProbeTarget = function (cfgStr) {
        try {
            var cfg = JSON.parse(cfgStr);
            var outs = Array.isArray(cfg && cfg.outbounds) ? cfg.outbounds : [];
            var o = null;
            for (var i = 0; i < outs.length; i++) if (outs[i] && outs[i].tag === 'proxy-hop1') { o = outs[i]; break; }
            if (!o) for (var j = 0; j < outs.length; j++) if (outs[j] && outs[j].tag === 'proxy') { o = outs[j]; break; }
            if (!o) o = outs[0];
            if (!o || !o.settings) return 'null';
            var s = o.settings, host = '', port = 0, udp = false;
            if (Array.isArray(s.vnext) && s.vnext[0]) { host = s.vnext[0].address; port = s.vnext[0].port; }
            else if (Array.isArray(s.servers) && s.servers[0]) { host = s.servers[0].address; port = s.servers[0].port; }
            else if (Array.isArray(s.peers) && s.peers[0] && s.peers[0].endpoint) {
                var m = /^(.*):(\d+)$/.exec(String(s.peers[0].endpoint));
                if (m) { host = m[1]; port = m[2]; }
                udp = true;
            } else if (s.address && s.port) { host = s.address; port = s.port; }
            host = unwrapIPv6(String(host || ''));
            port = parseInt(port, 10);
            if (!host || !(port > 0 && port < 65536)) return 'null';
            var ss = o.streamSettings || {};
            if (['wireguard', 'hysteria', 'masque'].indexOf(o.protocol) >= 0) udp = true;
            if (['kcp', 'mkcp', 'quic', 'hysteria', 'masque'].indexOf(ss.network) >= 0) udp = true;
            var alpn = ss.tlsSettings && ss.tlsSettings.alpn;
            if (Array.isArray(alpn) && alpn.length && alpn.every(function (a) { return String(a).trim().indexOf('h3') === 0; })) udp = true;
            return JSON.stringify({ host: host, port: port, udp: udp });
        } catch (e) { return 'null'; }
    };

    g.mvIsPlainUri = function (rawUri) {
        return JSON.stringify({
            plainVless: isPlainVlessUri(rawUri),
            plainTrojan: isPlainTrojanUri(rawUri)
        });
    };

    g.mvBuildRoutingPreset = function (name) {
        return JSON.stringify(buildRoutingPreset(name || 'auto'));
    };

    g.mvParseHostsEntries = function (text) {
        return JSON.stringify(parseHostsEntries(String(text || '')));
    };

    g.mvSerializeHostsEntries = function (entriesJson) {
        return serializeHostsFile(JSON.parse(entriesJson || '[]'));
    };

    g.mvValidateProConfig = function (text, isNonRoot, socksAddr, socksPort) {
        var warnings = [];
        var raw = String(text || '').trim();
        if (!raw) return JSON.stringify({ ok: false, errorKey: 'pro_err_empty', warnings: [] });
        var cfg;
        try { cfg = JSON.parse(raw); }
        catch (e) { return JSON.stringify({ ok: false, error: e.message || String(e), errorKey: 'pro_err_json', warnings: [] }); }
        if (!cfg || typeof cfg !== 'object' || Array.isArray(cfg)) {
            return JSON.stringify({ ok: false, error: 'root is not an object', errorKey: 'pro_err_json', warnings: [] });
        }
        var inbounds = Array.isArray(cfg.inbounds) ? cfg.inbounds : [];
        var outbounds = Array.isArray(cfg.outbounds) ? cfg.outbounds : [];
        if (!outbounds.length) return JSON.stringify({ ok: false, errorKey: 'pro_err_no_outbounds', warnings: [] });
        var tunIn = null;
        for (var i = 0; i < inbounds.length; i++) if (inbounds[i] && inbounds[i].protocol === 'tun') { tunIn = inbounds[i]; break; }
        if (!tunIn) return JSON.stringify({ ok: false, errorKey: 'pro_err_no_tun', warnings: [] });
        if ((tunIn.settings && tunIn.settings.name || '') !== 'xraytun0') return JSON.stringify({ ok: false, errorKey: 'pro_err_tun_name', warnings: [] });
        if (tunIn.tag !== 'tun-in') warnings.push({ key: 'pro_warn_tun_tag' });
        for (var j = 0; j < outbounds.length; j++) {
            var ob = outbounds[j];
            if (ob && ob.protocol !== 'blackhole' && ob.protocol !== 'dns' && ob.streamSettings && ob.streamSettings.sockopt && ob.streamSettings.sockopt.mark === 255) {
                warnings.push({ key: 'pro_warn_mark', tag: ob.tag || ob.protocol || '?' });
            }
        }
        _stripMark255(cfg);
        var socksIn = null;
        for (var k = 0; k < inbounds.length; k++) if (inbounds[k] && inbounds[k].protocol === 'socks' && inbounds[k].tag === 'socks-test-in') { socksIn = inbounds[k]; break; }
        if (!socksIn) warnings.push({ key: 'pro_warn_no_socks' });
        else if (!isNonRoot && (String(socksIn.port) !== String(socksPort) || socksIn.listen !== socksAddr)) warnings.push({ key: 'pro_warn_socks_addr' });
        var hasDir = false, hasBlk = false;
        for (var m = 0; m < outbounds.length; m++) {
            if (outbounds[m] && outbounds[m].tag === 'direct') hasDir = true;
            if (outbounds[m] && outbounds[m].tag === 'block') hasBlk = true;
        }
        if (!hasDir) warnings.push({ key: 'pro_warn_no_direct' });
        if (!hasBlk) warnings.push({ key: 'pro_warn_no_block' });
        var rules = cfg.routing && cfg.routing.rules;
        if (!Array.isArray(rules) || !rules.length) warnings.push({ key: 'pro_warn_no_rules' });
        else if (!rules.some(function (r) { return r && String(r.port || '') === '53'; })) warnings.push({ key: 'pro_warn_no_dns_rule' });
        return JSON.stringify({ ok: true, config: JSON.stringify(cfg, null, 2), warnings: warnings });
    };

    g.mvDefaultSettingsJson = function () {
        return JSON.stringify(advSettings);
    };

    g.mvCustomConfigTemplate = function () {
        return customConfigTemplate();
    };

    g.mvLanBypassCidrs = function () {
        return JSON.stringify(LAN_BYPASS_CIDRS);
    };

    g.mvBuildChainUri = function (hopsJson) {
        return buildChainUri(JSON.parse(hopsJson || '[]'));
    };

    g.mvParseChainHops = function (uri) {
        return JSON.stringify(parseChainHops(String(uri || '')));
    };

    g.mvGetFullNodeDetails = function (nodeJson) {
        var node = JSON.parse(nodeJson);
        var uri = String(node.rawUri || '').trim();
        var proto = node.protocol;
        var d = {
            name: node.name || 'Unnamed Node',
            address: node.address || '',
            port: String(node.port || '443'),
            uuid: node.uuid || '',
            encryption: 'none',
            vlessEncryption: 'none',
            flow: '',
            network: 'tcp',
            tcpHeaderType: 'none', tcpHttpHost: '', tcpHttpPath: '/',
            kcpHeader: 'none', kcpHost: '', kcpSeed: '',
            wsPath: '/', wsHost: '',
            httpupgradeHost: '', httpupgradePath: '/',
            xhttpMode: 'auto', xhttpHost: '', xhttpPath: '/', xhttpExtra: '',
            xdriveService: 'google-drive', xdriveFolder: '', xdriveSecrets: '', xdriveExtra: '',
            finalMask: '',
            h2Host: '', h2Path: '/',
            grpcMode: 'gun', grpcAuth: '', grpcServiceName: '',
            security: 'none', sni: '', fingerprint: 'chrome', alpn: '',
            publicKey: '', shortId: '', spiderX: '', pqv: '',
            allowInsecure: false, pcs: '', ech: '', vcn: '',
            spoof: '', spoofMethod: 'wrong-sequence', spoofCount: '1', spoofTTL: '',
            alterId: '0', headerType: 'none',
            wgSecretKey: '', wgPublicKey: '', wgPresharedKey: '', wgReserved: '', wgLocalAddress: '172.16.0.2/32', wgMTU: '1420',
            hy2ObfsType: '', hy2ObfsPassword: '', hy2MinPacket: '', hy2MaxPacket: '', hy2PortHopping: '', hy2HopInterval: '', hy2BandwidthDown: '', hy2BandwidthUp: '', hy2Sni: '',
            masqueHost: '', masquePath: '', masqueHeaders: '', masqueDns: '', masqueWarpPrivateKey: '', masqueWarpPublicKey: '', masqueAddress: '',
            proxyUsername: '', proxyPassword: '',
            ssMethod: 'aes-256-gcm'
        };
        if (proto === 'vmess') {
            try {
                var b64p = uri.indexOf('://') >= 0 ? uri.split('://')[1] : uri;
                var c = JSON.parse(decodeBase64(b64p.split('#')[0].trim()));
                d.address = c.add || ''; d.port = String(c.port || '443'); d.uuid = c.id || '';
                d.encryption = c.scy || 'none'; d.network = c.net || 'tcp'; d.security = c.tls || 'none';
                d.sni = c.sni || ''; d.alpn = c.alpn || '';
                d.allowInsecure = c.allowInsecure === true || c.allowInsecure === '1' || c.allowInsecure === 1;
                d.pcs = c.pcs || ''; d.ech = c.ech || ''; d.vcn = c.vcn || '';
                d.fingerprint = c.fp || 'chrome';
                d.spoof = c.spoof || ''; d.spoofMethod = c.spoofMethod || 'wrong-sequence';
                d.spoofCount = c.spoofCount !== undefined ? String(c.spoofCount) : '1';
                d.spoofTTL = c.spoofTTL !== undefined ? String(c.spoofTTL) : '';
                d.alterId = c.aid !== undefined ? String(c.aid) : '0';
                d.headerType = c.type || 'none';
                d.finalMask = _normFM(c.fm || c.finalmask);
                if (c.net === 'tcp') {
                    d.tcpHeaderType = c.type || 'none';
                    if (c.type === 'http') { d.tcpHttpHost = c.host || ''; d.tcpHttpPath = c.path || '/'; }
                } else if (c.net === 'kcp' || c.net === 'mkcp') {
                    d.kcpHeader = c.type || 'none'; d.kcpHost = c.host || ''; d.kcpSeed = c.seed || '';
                } else if (c.net === 'ws') {
                    d.wsPath = c.path || '/'; d.wsHost = c.host || '';
                } else if (c.net === 'httpupgrade') {
                    d.httpupgradeHost = c.host || ''; d.httpupgradePath = c.path || '/';
                } else if (c.net === 'xhttp' || c.net === 'splithttp') {
                    d.xhttpMode = c.mode || 'auto'; d.xhttpHost = c.host || ''; d.xhttpPath = c.path || '/';
                    d.xhttpExtra = c.extra ? JSON.stringify(c.extra) : '';
                } else if (c.net === 'h2' || c.net === 'http') {
                    d.h2Host = c.host || ''; d.h2Path = c.path || '/';
                } else if (c.net === 'grpc') {
                    d.grpcServiceName = c.path || ''; d.grpcMode = c.mode || 'gun'; d.grpcAuth = c.authority || '';
                }
            } catch (e) {}
            return JSON.stringify(d);
        }
        try {
            var fake = normalizeUriIPv6Host(uri).replace(/^(vless|trojan|wg|wireguard|hy2|hysteria2|masque|socks5|socks|ss|shadowsocks):\/\//i, 'https://');
            var u = new URL(fake);
            var p = u.searchParams;
            d.uuid = u.username ? decodeURIComponent(u.username) : '';
            if (proto !== 'shadowsocks' && proto !== 'ss') {
                d.address = unwrapIPv6(u.hostname);
                d.port = u.port || '443';
            }
            d.network = p.get('type') || 'tcp';
            d.security = p.get('security') || 'none';
            d.flow = p.get('flow') || '';
            d.sni = p.get('sni') || '';
            d.alpn = p.get('alpn') || '';
            d.fingerprint = p.get('fp') || 'chrome';
            d.spoof = p.get('spoof') || '';
            d.spoofMethod = p.get('spoofMethod') || 'wrong-sequence';
            d.spoofCount = p.get('spoofCount') || '1';
            d.spoofTTL = p.get('spoofTTL') || '';
            d.allowInsecure = p.get('insecure') === '1' || p.get('allowInsecure') === '1' || p.get('allowInsecure') === 'true';
            d.pcs = p.get('pcs') || ''; d.ech = p.get('ech') || ''; d.vcn = p.get('vcn') || '';
            d.finalMask = _normFM(p.get('fm') || p.get('finalmask'));
            d.vlessEncryption = p.get('encryption') || 'none';
            if (d.network === 'tcp') {
                d.tcpHeaderType = p.get('headerType') || 'none';
                if (d.tcpHeaderType === 'http') { d.tcpHttpHost = p.get('host') || ''; d.tcpHttpPath = p.get('path') || '/'; }
            } else if (d.network === 'kcp' || d.network === 'mkcp') {
                d.kcpHeader = p.get('headerType') || 'none'; d.kcpHost = p.get('host') || ''; d.kcpSeed = p.get('seed') || '';
            } else if (d.network === 'ws') {
                d.wsPath = p.get('path') || '/'; d.wsHost = p.get('host') || '';
            } else if (d.network === 'httpupgrade') {
                d.httpupgradeHost = p.get('host') || ''; d.httpupgradePath = p.get('path') || '/';
            } else if (d.network === 'xhttp' || d.network === 'splithttp') {
                d.xhttpMode = p.get('mode') || 'auto'; d.xhttpHost = p.get('host') || ''; d.xhttpPath = p.get('path') || '/';
                try { d.xhttpExtra = p.get('extra') ? JSON.stringify(JSON.parse(p.get('extra'))) : ''; } catch (e) { d.xhttpExtra = p.get('extra') || ''; }
            } else if (d.network === 'xdrive') {
                d.xdriveService = p.get('service') || 'google-drive'; d.xdriveFolder = p.get('folder') || ''; d.xdriveSecrets = p.get('secrets') || '';
                try { d.xdriveExtra = p.get('extra') ? JSON.stringify(JSON.parse(p.get('extra'))) : ''; } catch (e) { d.xdriveExtra = p.get('extra') || ''; }
            } else if (d.network === 'h2' || d.network === 'http') {
                d.h2Host = p.get('host') || ''; d.h2Path = p.get('path') || '/';
            } else if (d.network === 'grpc') {
                d.grpcServiceName = p.get('serviceName') || p.get('path') || ''; d.grpcMode = p.get('mode') || 'gun'; d.grpcAuth = p.get('authority') || '';
            }
            if (d.security === 'reality') {
                d.publicKey = p.get('pbk') || ''; d.shortId = p.get('sid') || ''; d.spiderX = p.get('spx') || ''; d.pqv = p.get('pqv') || '';
            }
        } catch (e) {}

        if (proto === 'shadowsocks') {
            var parsedSs = g.mvParseProxyUri(uri);
            if (parsedSs) { d.ssMethod = parsedSs.security || 'aes-256-gcm'; d.uuid = parsedSs.uuid || ''; }
        }
        if (proto === 'wireguard') {
            try {
                var wu = new URL(normalizeUriIPv6Host(uri).replace(/^(wg|wireguard):\/\//i, 'https://'));
                var wp = wu.searchParams;
                d.wgSecretKey = wu.username ? decodeURIComponent(wu.username) : '';
                d.wgPublicKey = wp.get('publickey') || wp.get('PublicKey') || '';
                d.wgPresharedKey = wp.get('presharedkey') || wp.get('PreSharedKey') || '';
                d.wgReserved = wp.get('reserved') || '';
                d.wgLocalAddress = wp.get('address') || wp.get('ip') || '172.16.0.2/32';
                d.wgMTU = String(wp.get('mtu') || '1420');
            } catch (e) {}
        }
        if (proto === 'hysteria2') {
            try {
                var hu = new URL(normalizeUriIPv6Host(uri).replace(/^(hy2|hysteria2):\/\//i, 'https://'));
                var hp = hu.searchParams;
                d.security = 'tls';
                d.uuid = hu.username ? decodeURIComponent(hu.username) : '';
                var obfs = hp.get('obfs-password') || hp.get('obfsPassword') || '';
                d.hy2ObfsPassword = obfs;
                var obt = (hp.get('obfs') || '').toLowerCase();
                d.hy2ObfsType = obfs ? (obt === 'gecko' ? 'gecko' : 'salamander') : '';
                d.hy2MinPacket = hp.get('minPacketSize') || '';
                d.hy2MaxPacket = hp.get('maxPacketSize') || '';
                d.pcs = hp.get('pinSHA256') || hp.get('pcs') || '';
                d.allowInsecure = hp.get('insecure') === '1' || hp.get('allowInsecure') === '1';
                d.hy2Sni = hp.get('sni') || hp.get('peer') || '';
                d.hy2BandwidthDown = hp.get('down') || hp.get('bandwidth') || '';
                d.hy2BandwidthUp = hp.get('up') || '';
                d.hy2PortHopping = hp.get('mport') || '';
                d.hy2HopInterval = hp.get('hopInterval') || '';
                d.ech = hp.get('ech') || '';
            } catch (e) {}
        }
        if (proto === 'masque') {
            try {
                var mu = new URL(normalizeUriIPv6Host(uri).replace(/^masque:\/\//i, 'https://'));
                var mp = mu.searchParams;
                d.uuid = ''; d.security = 'tls';
                var mqWpub = mp.get('publickey') || mp.get('wpub') || '';
                var mqWpk = mp.get('wpk') || (mqWpub && mu.username ? decodeURIComponent(mu.username) : '');
                var mqIsWarp = !!mqWpk;
                d.proxyUsername = (!mqIsWarp && mu.username) ? decodeURIComponent(mu.username) : '';
                d.proxyPassword = (!mqIsWarp && mu.password) ? decodeURIComponent(mu.password) : '';
                d.masqueHost = mp.get('host') || '';
                d.masquePath = mp.get('path') || '';
                d.masqueHeaders = mp.get('headers') || '';
                d.masqueDns = mp.get('dns') || '';
                d.masqueWarpPrivateKey = mqWpk;
                d.masqueWarpPublicKey = mqWpub;
                d.masqueAddress = mp.get('address') || '';
            } catch (e) {}
        }
        if (proto === 'socks' || proto === 'http') {
            try {
                var xu = new URL(normalizeUriIPv6Host(uri).replace(/^(socks5|socks):\/\//i, 'https://'));
                d.proxyUsername = xu.username ? decodeURIComponent(xu.username) : '';
                d.proxyPassword = xu.password ? decodeURIComponent(xu.password) : '';
            } catch (e) {}
        }
        return JSON.stringify(d);
    };

    function _fillTransportParams(params, d) {
        if (d.network === 'tcp' && d.tcpHeaderType && d.tcpHeaderType !== 'none') {
            params.set('headerType', d.tcpHeaderType);
            if (d.tcpHeaderType === 'http') {
                if (d.tcpHttpHost) params.set('host', d.tcpHttpHost);
                if (d.tcpHttpPath) params.set('path', d.tcpHttpPath);
            }
        } else if (d.network === 'kcp' || d.network === 'mkcp') {
            if (d.kcpHeader && d.kcpHeader !== 'none') params.set('headerType', d.kcpHeader);
            if (d.kcpHost) params.set('host', d.kcpHost);
            if (d.kcpSeed) params.set('seed', d.kcpSeed);
        } else if (d.network === 'ws') {
            if (d.wsPath) params.set('path', d.wsPath);
            if (d.wsHost) params.set('host', d.wsHost);
        } else if (d.network === 'httpupgrade') {
            if (d.httpupgradeHost) params.set('host', d.httpupgradeHost);
            if (d.httpupgradePath) params.set('path', d.httpupgradePath);
        } else if (d.network === 'xhttp' || d.network === 'splithttp') {
            if (d.xhttpMode && d.xhttpMode !== 'auto') params.set('mode', d.xhttpMode);
            if (d.xhttpHost) params.set('host', d.xhttpHost);
            if (d.xhttpPath) params.set('path', d.xhttpPath);
            if (d.xhttpExtra) params.set('extra', d.xhttpExtra);
        } else if (d.network === 'xdrive') {
            if (d.xdriveService) params.set('service', d.xdriveService);
            if (d.xdriveFolder) params.set('folder', d.xdriveFolder);
            if (d.xdriveSecrets) params.set('secrets', d.xdriveSecrets);
            if (d.xdriveExtra) params.set('extra', d.xdriveExtra);
        } else if (d.network === 'h2' || d.network === 'http') {
            if (d.h2Host) params.set('host', d.h2Host);
            if (d.h2Path) params.set('path', d.h2Path);
        } else if (d.network === 'grpc') {
            if (d.grpcServiceName) params.set('serviceName', d.grpcServiceName);
            if (d.grpcMode && d.grpcMode !== 'gun') params.set('mode', d.grpcMode);
            if (d.grpcAuth) params.set('authority', d.grpcAuth);
        }
    }

    g.mvSerializeNodeDetails = function (detailsJson, proto) {
        var d = JSON.parse(detailsJson);
        if (proto === 'shadowsocks') {
            var userPart = btoa((d.ssMethod || 'aes-256-gcm') + ':' + (d.uuid || ''));
            var urlStr = 'ss://' + userPart + '@' + bracketIPv6(d.address) + ':' + d.port;
            var p = new URLSearchParams();
            p.set('type', d.network || 'tcp');
            p.set('security', d.security || 'none');
            if (d.security === 'tls' || d.security === 'reality') {
                if (d.sni) p.set('sni', d.sni);
                if (d.alpn) p.set('alpn', d.alpn);
                if (d.fingerprint) p.set('fp', d.fingerprint);
                if (d.spoof) {
                    p.set('spoof', d.spoof); p.set('spoofMethod', d.spoofMethod || 'wrong-sequence'); p.set('spoofCount', d.spoofCount || '1');
                    if ((d.spoofMethod === 'low-ttl' || d.spoofMethod === 'decoy222') && parseInt(d.spoofTTL, 10) > 0) p.set('spoofTTL', String(parseInt(d.spoofTTL, 10)));
                }
            }
            if (d.security === 'tls') { if (d.pcs) p.set('pcs', d.pcs); if (d.ech) p.set('ech', d.ech); if (d.vcn) p.set('vcn', d.vcn); }
            _fillTransportParams(p, d);
            if (d.security === 'reality') {
                if (d.publicKey) p.set('pbk', d.publicKey); if (d.shortId) p.set('sid', d.shortId);
                if (d.spiderX) p.set('spx', d.spiderX); if (d.pqv) p.set('pqv', d.pqv);
            }
            if (d.finalMask) p.set('fm', d.finalMask);
            var ps = p.toString(); if (ps) urlStr += '?' + ps;
            if (d.name) urlStr += '#' + encodeURIComponent(d.name);
            return urlStr;
        }
        if (proto === 'wireguard') {
            var wp = new URLSearchParams();
            if (d.wgPublicKey) wp.set('publickey', d.wgPublicKey);
            if (d.wgPresharedKey) wp.set('presharedkey', d.wgPresharedKey);
            if (d.wgReserved) wp.set('reserved', d.wgReserved);
            if (d.wgLocalAddress) wp.set('address', d.wgLocalAddress);
            if (d.wgMTU) wp.set('mtu', d.wgMTU);
            var wu = d.wgSecretKey ? encodeURIComponent(d.wgSecretKey) : '';
            var wurl = 'wireguard://' + wu + '@' + bracketIPv6(d.address) + ':' + d.port;
            var wps = wp.toString(); if (wps) wurl += '?' + wps;
            if (d.name) wurl += '#' + encodeURIComponent(d.name);
            return wurl;
        }
        if (proto === 'hysteria2') {
            var hp = new URLSearchParams();
            hp.set('security', 'tls'); hp.set('insecure', d.allowInsecure ? '1' : '0');
            if (d.hy2ObfsPassword && d.hy2ObfsType !== 'none') {
                var isG = d.hy2ObfsType === 'gecko';
                hp.set('obfs', isG ? 'gecko' : 'salamander'); hp.set('obfs-password', d.hy2ObfsPassword);
                if (isG) { if (d.hy2MinPacket) hp.set('minPacketSize', d.hy2MinPacket); if (d.hy2MaxPacket) hp.set('maxPacketSize', d.hy2MaxPacket); }
            }
            if (d.pcs) hp.set('pinSHA256', d.pcs); if (d.hy2Sni) hp.set('sni', d.hy2Sni);
            if (d.hy2BandwidthDown) hp.set('down', d.hy2BandwidthDown); if (d.hy2BandwidthUp) hp.set('up', d.hy2BandwidthUp);
            if (d.hy2PortHopping) hp.set('mport', d.hy2PortHopping); if (d.hy2HopInterval) hp.set('hopInterval', d.hy2HopInterval);
            if (d.ech) hp.set('ech', d.ech); if (d.finalMask) hp.set('fm', d.finalMask);
            var hurl = 'hysteria2://' + (d.uuid ? encodeURIComponent(d.uuid) : '') + '@' + bracketIPv6(d.address) + ':' + d.port + '?' + hp.toString();
            if (d.name) hurl += '#' + encodeURIComponent(d.name);
            return hurl;
        }
        if (proto === 'masque') {
            var mp = new URLSearchParams();
            mp.set('type', 'masque'); mp.set('security', 'tls');
            if (d.masqueHost) mp.set('host', d.masqueHost); if (d.masquePath) mp.set('path', d.masquePath);
            if (d.masqueHeaders) mp.set('headers', d.masqueHeaders); if (d.masqueDns) mp.set('dns', d.masqueDns);
            if (d.masqueWarpPrivateKey) { if (d.masqueWarpPublicKey) mp.set('publickey', d.masqueWarpPublicKey); if (d.masqueAddress) mp.set('address', d.masqueAddress); }
            if (d.sni) mp.set('sni', d.sni); mp.set('alpn', d.alpn || 'h3');
            if (d.fingerprint && d.fingerprint !== 'chrome') mp.set('fp', d.fingerprint);
            if (d.pcs) mp.set('pcs', d.pcs); if (d.vcn) mp.set('vcn', d.vcn);
            mp.set('insecure', '0'); mp.set('allowInsecure', '0');
            if (d.finalMask) mp.set('fm', d.finalMask);
            var mauth = '';
            if (d.masqueWarpPrivateKey) mauth = encodeURIComponent(d.masqueWarpPrivateKey) + '@';
            else if (d.proxyUsername || d.proxyPassword) {
                mauth = encodeURIComponent(d.proxyUsername || '');
                if (d.proxyPassword) mauth += ':' + encodeURIComponent(d.proxyPassword);
                mauth += '@';
            }
            var murl = 'masque://' + mauth + bracketIPv6(d.address) + ':' + d.port + '?' + mp.toString();
            if (d.name) murl += '#' + encodeURIComponent(d.name);
            return murl;
        }
        if (proto === 'socks' || proto === 'http') {
            var sauth = '';
            if (d.proxyUsername) { sauth = encodeURIComponent(d.proxyUsername); if (d.proxyPassword) sauth += ':' + encodeURIComponent(d.proxyPassword); sauth += '@'; }
            var surl = proto + '://' + sauth + bracketIPv6(d.address) + ':' + d.port;
            if (d.name) surl += '#' + encodeURIComponent(d.name);
            return surl;
        }
        if (proto === 'vmess') {
            var vc = {
                v: '2', ps: d.name, add: d.address, port: parseInt(d.port, 10) || 443, id: d.uuid,
                aid: parseInt(d.alterId, 10) || 0, scy: d.encryption || 'none', net: d.network,
                tls: d.security === 'tls' ? 'tls' : 'none', sni: d.security === 'tls' ? d.sni : '',
                alpn: d.security === 'tls' ? d.alpn : '', type: 'none', host: '', path: ''
            };
            if (d.security === 'tls') {
                if (d.fingerprint) vc.fp = d.fingerprint;
                if (d.pcs) vc.pcs = d.pcs; if (d.ech) vc.ech = d.ech; if (d.vcn) vc.vcn = d.vcn;
                if (d.spoof) { vc.spoof = d.spoof; vc.spoofMethod = d.spoofMethod || 'wrong-sequence'; vc.spoofCount = parseInt(d.spoofCount, 10) || 1; vc.spoofTTL = d.spoofTTL || ''; }
            }
            if (d.network === 'tcp') { vc.type = d.tcpHeaderType || 'none'; if (d.tcpHeaderType === 'http') { vc.host = d.tcpHttpHost; vc.path = d.tcpHttpPath; } }
            else if (d.network === 'kcp' || d.network === 'mkcp') { vc.type = d.kcpHeader || 'none'; vc.host = d.kcpHost || ''; vc.seed = d.kcpSeed || ''; }
            else if (d.network === 'ws') { vc.path = d.wsPath || '/'; vc.host = d.wsHost || ''; }
            else if (d.network === 'httpupgrade') { vc.host = d.httpupgradeHost || ''; vc.path = d.httpupgradePath || '/'; }
            else if (d.network === 'xhttp' || d.network === 'splithttp') { vc.mode = d.xhttpMode || 'auto'; vc.host = d.xhttpHost || ''; vc.path = d.xhttpPath || '/'; if (d.xhttpExtra) { try { vc.extra = JSON.parse(d.xhttpExtra); } catch (e) {} } }
            else if (d.network === 'h2' || d.network === 'http') { vc.host = d.h2Host || ''; vc.path = d.h2Path || '/'; }
            else if (d.network === 'grpc') { vc.path = d.grpcServiceName || ''; vc.mode = d.grpcMode || 'gun'; vc.authority = d.grpcAuth || ''; }
            if (d.finalMask) { try { vc.fm = JSON.parse(d.finalMask); } catch (e) {} }
            return 'vmess://' + utoa(JSON.stringify(vc));
        }
        var ustr = proto + '://' + encodeURIComponent(d.uuid || '') + '@' + bracketIPv6(d.address) + ':' + d.port;
        var qp = new URLSearchParams();
        if (d.network && d.network !== 'tcp') qp.set('type', d.network);
        if (d.security && d.security !== 'none') qp.set('security', d.security);
        if (proto === 'vless' && d.flow && (d.security === 'tls' || d.security === 'reality')) qp.set('flow', d.flow);
        if (d.security === 'tls' || d.security === 'reality') {
            if (d.sni) qp.set('sni', d.sni); if (d.alpn) qp.set('alpn', d.alpn); if (d.fingerprint) qp.set('fp', d.fingerprint);
            if (d.spoof) {
                qp.set('spoof', d.spoof); qp.set('spoofMethod', d.spoofMethod || 'wrong-sequence'); qp.set('spoofCount', d.spoofCount || '1');
                if ((d.spoofMethod === 'low-ttl' || d.spoofMethod === 'decoy222') && parseInt(d.spoofTTL, 10) > 0) qp.set('spoofTTL', String(parseInt(d.spoofTTL, 10)));
            }
        }
        if (d.security === 'tls') { if (d.pcs) qp.set('pcs', d.pcs); if (d.ech) qp.set('ech', d.ech); if (d.vcn) qp.set('vcn', d.vcn); }
        _fillTransportParams(qp, d);
        if (d.security === 'reality') {
            if (d.publicKey) qp.set('pbk', d.publicKey); if (d.shortId) qp.set('sid', d.shortId);
            if (d.spiderX) qp.set('spx', d.spiderX); if (d.pqv) qp.set('pqv', d.pqv);
        }
        if (proto === 'vless' && d.vlessEncryption && d.vlessEncryption !== 'none') qp.set('encryption', d.vlessEncryption);
        if (d.finalMask) qp.set('fm', d.finalMask);
        var qstr = qp.toString(); if (qstr) ustr += '?' + qstr;
        if (d.name) ustr += '#' + encodeURIComponent(d.name);
        return ustr;
    };
})(globalThis);
