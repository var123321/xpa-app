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
 * Reports whether the page is playing media, so the browser can:
 *  - float an *inline* <video> into picture-in-picture when the user leaves the app, and
 *  - keep audio alive in the background instead of pausing the WebView.
 *
 * Media events (play/pause/...) do not bubble, but they DO capture, so a single capture-phase
 * listener on `document` catches every media element — including ones the page creates later.
 * That avoids a MutationObserver entirely.
 *
 * The bridge is called only when the aggregate state actually changes: `timeupdate`-class
 * events are frequent and crossing the JNI boundary on each one would be wasteful.
 */
(function () {
    if (window.__apexMediaPlaybackInstalled) {
        return;
    }
    window.__apexMediaPlaybackInstalled = true;

    var lastKey = null;

    function report() {
        var elements = document.querySelectorAll('video, audio');
        var playing = false;
        var videoPlaying = false;
        var width = 0;
        var height = 0;
        var src = '';

        for (var i = 0; i < elements.length; i++) {
            var el = elements[i];
            // readyState < 2 means no current frame/data yet: preloading, not playing.
            if (el.paused || el.ended || el.readyState < 2) {
                continue;
            }
            playing = true;
            // currentSrc is what the element is actually playing, whatever the URL looks like.
            // This is how a media file with no extension in its path still gets found.
            src = el.currentSrc || el.src || src;
            if (el.tagName === 'VIDEO' && el.videoWidth > 0 && el.videoHeight > 0) {
                videoPlaying = true;
                width = el.videoWidth;
                height = el.videoHeight;
            }
        }

        var key = playing + ':' + videoPlaying + ':' + width + 'x' + height + ':' + src;
        if (key === lastKey) {
            return;
        }
        lastKey = key;

        try {
            if (window.ApexMediaPlayback) {
                window.ApexMediaPlayback.onStateChanged(playing, videoPlaying, width, height, src);
            }
        } catch (e) {
            // Bridge already detached (page tearing down) — nothing to report to.
        }
    }

    var events = ['play', 'playing', 'pause', 'ended', 'emptied', 'loadedmetadata', 'volumechange'];
    for (var j = 0; j < events.length; j++) {
        document.addEventListener(events[j], function () {
            // Deferred: at event time the element's own flags are not updated yet.
            setTimeout(report, 0);
        }, true);
    }

    document.addEventListener('DOMContentLoaded', report, true);
    window.addEventListener('load', report, true);
    // Leaving the page must not leave the browser believing audio is still playing.
    window.addEventListener('pagehide', function () {
        lastKey = null;
        try {
            if (window.ApexMediaPlayback) {
                window.ApexMediaPlayback.onStateChanged(false, false, 0, 0, '');
            }
        } catch (e) {
        }
    }, true);

    report();

    /* ------------------------------------------------------------------------------------
     * PiP theatre mode.
     *
     * Android's activity picture-in-picture shows the whole page scaled down — toolbar,
     * sidebar, comments and all — so the video ends up as a small rectangle inside a tiny
     * copy of the website. While in PiP we pin the playing video over the entire viewport so
     * the floating window shows the video and nothing else, then put it back on exit.
     *
     * Caveat: `position: fixed` resolves against the nearest transformed ancestor, so on a
     * site that wraps its player in `transform` the video will not reach the viewport edges.
     * Acceptable — it is still far better than a shrunken page.
     * ---------------------------------------------------------------------------------- */
    var pipState = null;

    function largestPlayingVideo() {
        var videos = document.querySelectorAll('video');
        var best = null;
        var bestArea = 0;
        for (var i = 0; i < videos.length; i++) {
            var v = videos[i];
            if (v.paused || v.ended || v.readyState < 2) {
                continue;
            }
            var r = v.getBoundingClientRect();
            var area = Math.max(0, r.width) * Math.max(0, r.height);
            if (area >= bestArea) {
                bestArea = area;
                best = v;
            }
        }
        return best;
    }

    window.__apexPipEnter = function () {
        if (pipState) {
            return true;
        }
        var video = largestPlayingVideo();
        if (!video) {
            return false;
        }

        pipState = {
            video: video,
            cssText: video.getAttribute('style') || '',
            htmlOverflow: document.documentElement.style.overflow,
            bodyOverflow: document.body ? document.body.style.overflow : ''
        };

        var pinned = {
            position: 'fixed',
            top: '0',
            left: '0',
            width: '100vw',
            height: '100vh',
            'max-width': 'none',
            'max-height': 'none',
            margin: '0',
            padding: '0',
            'object-fit': 'contain',
            background: '#000',
            'z-index': '2147483647'
        };
        for (var prop in pinned) {
            if (pinned.hasOwnProperty(prop)) {
                video.style.setProperty(prop, pinned[prop], 'important');
            }
        }

        document.documentElement.style.overflow = 'hidden';
        if (document.body) {
            document.body.style.overflow = 'hidden';
        }
        return true;
    };

    window.__apexPipExit = function () {
        if (!pipState) {
            return;
        }
        var video = pipState.video;
        if (video) {
            if (pipState.cssText) {
                video.setAttribute('style', pipState.cssText);
            } else {
                video.removeAttribute('style');
            }
        }
        document.documentElement.style.overflow = pipState.htmlOverflow;
        if (document.body) {
            document.body.style.overflow = pipState.bodyOverflow;
        }
        pipState = null;
    };
})();
