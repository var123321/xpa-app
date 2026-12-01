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
 * Runs the installed `@run-at document-start` userscripts before the page's own code.
 *
 * Registered with WebViewCompat.addDocumentStartJavaScript(), which is the only way to get a
 * script into a page *before* it starts parsing. evaluateJavascript() from onPageStarted() is
 * always too late — the page's inline scripts have already run by then, which is why scripts
 * that hook fetch/XHR never saw the first requests.
 *
 * The native side substitutes __APEX_SCRIPTS__ with a JSON array of
 * { name, code, match[], include[], exclude[] }. Matching has to happen here rather than in
 * Kotlin because a single registered script serves every URL.
 *
 * The pattern semantics mirror UserScript.matchesPattern(): `/.../` is a raw regular expression,
 * anything else is a glob where only `*` is special.
 */
(function () {
    var scripts = __APEX_SCRIPTS__;
    if (!scripts || !scripts.length) {
        return;
    }

    function escapeRegex(text) {
        var out = '';
        for (var i = 0; i < text.length; i++) {
            var c = text.charAt(i);
            if ('\\^$.|?*+()[]{}'.indexOf(c) >= 0) {
                out += '\\';
            }
            out += c;
        }
        return out;
    }

    function matches(url, pattern) {
        if (pattern.length > 2 && pattern.charAt(0) === '/' && pattern.charAt(pattern.length - 1) === '/') {
            try {
                return new RegExp(pattern.slice(1, -1)).test(url);
            } catch (e) {
                return false;
            }
        }
        var parts = pattern.split('*');
        var regex = '^';
        for (var i = 0; i < parts.length; i++) {
            if (i > 0) {
                regex += '.*';
            }
            regex += escapeRegex(parts[i]);
        }
        regex += '$';
        try {
            return new RegExp(regex).test(url);
        } catch (e) {
            return false;
        }
    }

    var href = location.href;

    for (var s = 0; s < scripts.length; s++) {
        var script = scripts[s];

        var excluded = false;
        for (var e = 0; e < script.exclude.length; e++) {
            if (matches(href, script.exclude[e])) {
                excluded = true;
                break;
            }
        }
        if (excluded) {
            continue;
        }

        var patterns = script.match.length ? script.match : script.include;
        var hit = false;
        for (var m = 0; m < patterns.length; m++) {
            if (matches(href, patterns[m])) {
                hit = true;
                break;
            }
        }
        if (!hit) {
            continue;
        }

        try {
            // Indirect eval: run in global scope like a userscript, not in this function's scope.
            (0, eval)(script.code);
        } catch (err) {
            console.error('apex: document-start "' + script.name + '" - ' + err);
        }
    }
})();
