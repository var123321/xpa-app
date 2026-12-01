/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Fulguris/blob/main/LICENSE.CPAL-1.0.
 * The License is based on the Mozilla Public License Version 1.1, but Sections 14 and 15 have been
 * added to cover use of software over a computer network and provide for limited attribution for
 * the Original Developer. In addition, Exhibit A has been modified to be consistent with Exhibit B.
 *
 * Software distributed under the License is distributed on an "AS IS" basis, WITHOUT WARRANTY OF
 * ANY KIND, either express or implied. See the License for the specific language governing rights
 * and limitations under the License.
 *
 * The Original Code is Fulguris.
 *
 * All portions of the code written by Stéphane Lenclud are Copyright © 2020 Stéphane Lenclud.
 * All Rights Reserved.
 */

/*
 * The subset of the Greasemonkey / Tampermonkey API that userscripts actually rely on.
 *
 * Without this, a script that calls GM_xmlhttpRequest throws ReferenceError on its first line and
 * dies silently — which is why nearly every Greasy Fork script used to do nothing here.
 *
 * Injected before every userscript batch. Idempotent: the guard below makes a second injection a
 * no-op, which matters because the same prelude is also registered as a document-start script.
 *
 * `window.ApexGM` is the native side (see WebViewEx.GmBridge). Every call is guarded so the
 * prelude still works if the bridge is missing.
 */
(function () {
    if (window.__apexGmInstalled) {
        return;
    }
    window.__apexGmInstalled = true;

    var bridge = window.ApexGM || null;

    // Origin-checked transport for GM_xmlhttpRequest (see WebViewEx.initGmHttpPort).
    //
    // Preferred over `bridge.xhr` because native can see which frame posted — a
    // @JavascriptInterface object cannot — so a cross-origin iframe is refused instead of
    // quietly borrowing the top-level page's userscript. Replies come back on this same port,
    // which also means a request made from a subframe is answered in that subframe.
    var httpPort = window.ApexGMHttp || null;
    var httpPortReady = false;
    if (httpPort && typeof httpPort.postMessage === 'function') {
        try {
            httpPort.onmessage = function (event) {
                var message;
                try {
                    message = JSON.parse(event.data);
                } catch (e) {
                    return;
                }
                window.__apexGmXhrDone(message.id, message.result);
            };
            httpPortReady = true;
        } catch (e) {
            httpPortReady = false;
        }
    }

    // A userscript already runs in the page's own JS world here, so there is no separate
    // privileged scope to expose — `unsafeWindow` is simply the page window.
    try {
        window.unsafeWindow = window;
    } catch (e) {
    }

    window.GM_info = window.GM_info || {
        scriptHandler: 'Apex Browser',
        version: '1.0',
        script: { name: '', namespace: '', version: '', description: '' }
    };

    window.GM_addStyle = window.GM_addStyle || function (css) {
        var style = document.createElement('style');
        style.textContent = css;
        (document.head || document.documentElement).appendChild(style);
        return style;
    };

    window.GM_addElement = window.GM_addElement || function (tag, attrs) {
        var el = document.createElement(tag);
        if (attrs) {
            for (var key in attrs) {
                if (attrs.hasOwnProperty(key)) {
                    el.setAttribute(key, attrs[key]);
                }
            }
        }
        (document.head || document.documentElement).appendChild(el);
        return el;
    };

    // Values are JSON encoded so objects, arrays, numbers and booleans survive the round trip.
    window.GM_setValue = window.GM_setValue || function (key, value) {
        if (!bridge) {
            return;
        }
        try {
            bridge.setValue(String(key), JSON.stringify(value));
        } catch (e) {
        }
    };

    window.GM_getValue = window.GM_getValue || function (key, defaultValue) {
        if (!bridge) {
            return defaultValue;
        }
        try {
            var raw = bridge.getValue(String(key));
            if (raw === null || raw === undefined || raw === '') {
                return defaultValue;
            }
            return JSON.parse(raw);
        } catch (e) {
            return defaultValue;
        }
    };

    window.GM_deleteValue = window.GM_deleteValue || function (key) {
        if (!bridge) {
            return;
        }
        try {
            bridge.deleteValue(String(key));
        } catch (e) {
        }
    };

    window.GM_listValues = window.GM_listValues || function () {
        if (!bridge) {
            return [];
        }
        try {
            return JSON.parse(bridge.listValues() || '[]');
        } catch (e) {
            return [];
        }
    };

    var xhrSeq = 0;
    var pending = {};

    window.GM_xmlhttpRequest = window.GM_xmlhttpRequest || function (details) {
        var id = ++xhrSeq;
        pending[id] = details;
        var headers = details.headers ? JSON.stringify(details.headers) : '';
        var body = details.data === null || details.data === undefined ? '' : String(details.data);
        try {
            var method = (details.method || 'GET').toUpperCase();
            if (httpPortReady) {
                httpPort.postMessage(JSON.stringify({
                    id: String(id),
                    method: method,
                    url: details.url,
                    headers: headers,
                    data: body
                }));
            } else if (bridge) {
                bridge.xhr(String(id), method, details.url, headers, body);
            } else {
                throw new Error('no GM transport');
            }
        } catch (e) {
            pending[id] = null;
            if (details.onerror) {
                details.onerror({ readyState: 4, error: String(e) });
            }
        }
        return {
            abort: function () {
                pending[id] = null;
            }
        };
    };

    // Called from native once the request finishes. `resultJson` is a JSON array so the whole
    // response crosses the bridge in one string instead of five escaped arguments.
    window.__apexGmXhrDone = function (id, resultJson) {
        var args;
        try {
            args = JSON.parse(resultJson);
        } catch (e) {
            return;
        }
        var details = pending[id];
        if (!details) {
            return;
        }
        pending[id] = null;

        var status = args[0];
        var body = args[1];
        var headers = args[2];
        var finalUrl = args[3];
        var error = args[4];

        var response = {
            readyState: 4,
            status: status,
            statusText: '',
            responseText: body,
            response: body,
            responseHeaders: headers,
            finalUrl: finalUrl
        };

        if (error) {
            if (details.onerror) {
                details.onerror({ readyState: 4, status: status, error: error });
            }
            return;
        }
        if (details.onload) {
            details.onload(response);
        }
        if (details.onreadystatechange) {
            details.onreadystatechange(response);
        }
    };

    window.GM_notification = window.GM_notification || function (details) {
        var text = typeof details === 'string' ? details : (details && details.text) || '';
        try {
            if (window.Notification && Notification.permission === 'granted') {
                new Notification('', { body: text });
                return;
            }
        } catch (e) {
        }
        console.log('GM_notification: ' + text);
    };

    window.GM_openInTab = window.GM_openInTab || function (url) {
        window.open(url, '_blank');
    };

    window.GM_download = window.GM_download || function (details) {
        if (!bridge) {
            return;
        }
        var url = typeof details === 'string' ? details : (details && details.url);
        if (!url) {
            return;
        }
        try {
            bridge.download(url, (details && details.name) || '');
        } catch (e) {
        }
    };

    // No script-menu UI yet; accepting the call keeps scripts from throwing.
    window.GM_registerMenuCommand = window.GM_registerMenuCommand || function () {
    };
})();
