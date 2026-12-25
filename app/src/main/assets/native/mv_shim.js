(function (g) {
    'use strict';

    g.window = g;
    g.self = g;
    if (typeof g.console === 'undefined') {
        g.console = {
            log: function () {},
            warn: function () {},
            error: function () {}
        };
    }

    var _memStorage = Object.create(null);
    g.localStorage = {
        getItem: function (k) { return Object.prototype.hasOwnProperty.call(_memStorage, k) ? _memStorage[k] : null; },
        setItem: function (k, v) { _memStorage[k] = String(v); },
        removeItem: function (k) { delete _memStorage[k]; }
    };

    g.btoa = function (binStr) {
        return mvHost.b64Encode(String(binStr == null ? '' : binStr));
    };

    g.atob = function (b64) {
        return mvHost.b64Decode(String(b64 == null ? '' : b64));
    };

    g.TextEncoder = function TextEncoder() {};
    g.TextEncoder.prototype.encode = function (str) {
        var utf8 = unescape(encodeURIComponent(String(str == null ? '' : str)));
        var arr = new Uint8Array(utf8.length);
        for (var i = 0; i < utf8.length; i++) arr[i] = utf8.charCodeAt(i);
        return arr;
    };

    g.TextDecoder = function TextDecoder() {};
    g.TextDecoder.prototype.decode = function (bytes) {
        if (!bytes) return '';
        var bin = '';
        for (var i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i] & 0xff);
        return decodeURIComponent(escape(bin));
    };

    g.Intl = g.Intl || {};
    g.Intl.DateTimeFormat = function () {
        return {
            resolvedOptions: function () {
                return { timeZone: mvHost.timeZone() || '' };
            }
        };
    };

    function _decParam(s) {
        return decodeURIComponent(String(s).replace(/\+/g, '%20'));
    }

    function _encParam(s) {
        return encodeURIComponent(String(s)).replace(/%20/g, '+');
    }

    function URLSearchParams(init) {
        this._entries = [];
        if (!init) return;
        if (typeof init === 'string') {
            var q = init.charAt(0) === '?' ? init.slice(1) : init;
            if (!q) return;
            var parts = q.split('&');
            for (var i = 0; i < parts.length; i++) {
                var seg = parts[i];
                if (!seg) continue;
                var eq = seg.indexOf('=');
                if (eq < 0) this._entries.push([_decParam(seg), '']);
                else this._entries.push([_decParam(seg.slice(0, eq)), _decParam(seg.slice(eq + 1))]);
            }
        } else if (typeof init === 'object') {
            var keys = Object.keys(init);
            for (var j = 0; j < keys.length; j++) {
                this._entries.push([String(keys[j]), String(init[keys[j]])]);
            }
        }
    }
    URLSearchParams.prototype.get = function (name) {
        var n = String(name);
        for (var i = 0; i < this._entries.length; i++) {
            if (this._entries[i][0] === n) return this._entries[i][1];
        }
        return null;
    };
    URLSearchParams.prototype.getAll = function (name) {
        var n = String(name), out = [];
        for (var i = 0; i < this._entries.length; i++) {
            if (this._entries[i][0] === n) out.push(this._entries[i][1]);
        }
        return out;
    };
    URLSearchParams.prototype.has = function (name) { return this.get(name) !== null; };
    URLSearchParams.prototype.set = function (name, val) {
        var n = String(name), v = String(val), placed = false, next = [];
        for (var i = 0; i < this._entries.length; i++) {
            if (this._entries[i][0] === n) {
                if (!placed) { next.push([n, v]); placed = true; }
            } else {
                next.push(this._entries[i]);
            }
        }
        if (!placed) next.push([n, v]);
        this._entries = next;
    };
    URLSearchParams.prototype.append = function (name, val) {
        this._entries.push([String(name), String(val)]);
    };
    URLSearchParams.prototype.delete = function (name) {
        var n = String(name), next = [];
        for (var i = 0; i < this._entries.length; i++) {
            if (this._entries[i][0] !== n) next.push(this._entries[i]);
        }
        this._entries = next;
    };
    URLSearchParams.prototype.forEach = function (fn, thisArg) {
        for (var i = 0; i < this._entries.length; i++) {
            fn.call(thisArg, this._entries[i][1], this._entries[i][0], this);
        }
    };
    URLSearchParams.prototype.toString = function () {
        var out = [];
        for (var i = 0; i < this._entries.length; i++) {
            out.push(_encParam(this._entries[i][0]) + '=' + _encParam(this._entries[i][1]));
        }
        return out.join('&');
    };
    g.URLSearchParams = URLSearchParams;

    function URL(raw) {
        var s = String(raw || '').trim();
        var scMatch = /^([a-zA-Z][a-zA-Z0-9+.-]*):\/\/(.*)$/.exec(s);
        if (!scMatch) throw new TypeError('Invalid URL: ' + s);
        var scheme = scMatch[1].toLowerCase();
        var rest = scMatch[2];
        var hash = '';
        var hIdx = rest.indexOf('#');
        if (hIdx >= 0) {
            hash = rest.slice(hIdx);
            rest = rest.slice(0, hIdx);
        }
        var search = '';
        var qIdx = rest.indexOf('?');
        if (qIdx >= 0) {
            search = rest.slice(qIdx);
            rest = rest.slice(0, qIdx);
        }
        var slashIdx = rest.indexOf('/');
        var auth = slashIdx >= 0 ? rest.slice(0, slashIdx) : rest;
        var pathname = slashIdx >= 0 ? rest.slice(slashIdx) : '/';

        var username = '', password = '', hostPort = auth;
        var atIdx = auth.lastIndexOf('@');
        if (atIdx >= 0) {
            var userInfo = auth.slice(0, atIdx);
            hostPort = auth.slice(atIdx + 1);
            var colIdx = userInfo.indexOf(':');
            if (colIdx >= 0) {
                username = userInfo.slice(0, colIdx);
                password = userInfo.slice(colIdx + 1);
            } else {
                username = userInfo;
            }
        }

        var hostname = hostPort, port = '';
        if (hostPort.charAt(0) === '[') {
            var endB = hostPort.indexOf(']');
            if (endB < 0) throw new TypeError('Invalid IPv6 host');
            hostname = hostPort.slice(0, endB + 1).toLowerCase();
            if (hostPort.charAt(endB + 1) === ':') {
                port = hostPort.slice(endB + 2);
            }
        } else {
            var cIdx = hostPort.lastIndexOf(':');
            if (cIdx >= 0) {
                hostname = hostPort.slice(0, cIdx).toLowerCase();
                port = hostPort.slice(cIdx + 1);
            } else {
                hostname = hostPort.toLowerCase();
            }
        }
        if ((scheme === 'http' && port === '80') || (scheme === 'https' && port === '443')) {
            port = '';
        }
        this.protocol = scheme + ':';
        this.username = username;
        this.password = password;
        this.hostname = hostname;
        this.port = port;
        this.host = port ? (hostname + ':' + port) : hostname;
        this.origin = scheme + '://' + this.host;
        this.pathname = pathname || '/';
        this.search = search === '?' ? '' : search;
        this.hash = hash === '#' ? '' : hash;
        this.href = this.origin + this.pathname + this.search + this.hash;
        this.searchParams = new URLSearchParams(search);
    }
    g.URL = URL;

    g.ksu = {
        mode: function () { return mvHost.mode(); },
        moddir: function () { return mvHost.moddir(); },
        datadir: function () { return mvHost.datadir(); },
        stubdir: function () { return mvHost.stubdir(); },
        socksLoopback: function () { return mvHost.socksLoopback(); },
        getPackagesInfo: function (namesJson) { return mvHost.getPackagesInfo(namesJson); },
        getSystemDnsServers: function () { return mvHost.getSystemDnsServers(); },
        localAddresses: function () { return mvHost.localAddresses(); }
    };
})(globalThis);
