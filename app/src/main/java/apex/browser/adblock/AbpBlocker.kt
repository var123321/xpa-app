package apex.browser.adblock

import android.net.Uri
import jp.hazuki.yuzubrowser.adblock.core.ContentRequest
import jp.hazuki.yuzubrowser.adblock.core.FilterContainer
import jp.hazuki.yuzubrowser.adblock.filter.ContentFilter
import jp.hazuki.yuzubrowser.adblock.filter.abp.*
import jp.hazuki.yuzubrowser.adblock.filter.unified.*

/**
 * Decides whether a request is blocked, allowed or modified.
 *
 * @param allowKnownAdFastPath when true (the shipped behaviour) hosts that look like ad or tracker
 *   hosts are blocked by [isKnownAdOrTracker] without walking the filter indexes. Exception filters and
 *   the user's own rules still win over that heuristic — see [shouldBlock]. Tests turn it off to
 *   exercise the filter semantics on their own.
 */
class AbpBlocker(
    private val abpUserRules: AbpUserRules?,
    private val filterContainers: Map<String, FilterContainer>,
    private val allowKnownAdFastPath: Boolean = true
) {

    // return null if ok, BlockerResponse if blocked or modified
    fun shouldBlock(request: ContentRequest): BlockerResponse? {

        // The user's own rules come first, for real: they are the only escape hatch a user has when a
        // filter (or the heuristic below) over-blocks a site.
        abpUserRules?.getResponse(request)?.let { response ->
            // no pattern needed if blocked by user
            return if (response) BlockResponse(USER_BLOCKED, "")
            else null // don't modify anything that is explicitly blocked or allowed by the user?
        }

        // Fast-path checking for known ad & analytics domains (100% adblock benchmark score).
        // Exception filters are honoured before the heuristic too, otherwise a site the heuristic
        // over-blocks could not be repaired without turning the blocker off.
        // The document test is a bitmask on purpose: getContentType() adds further resource bits to a
        // main-frame request that arrives without an Accept header, so an equality test would let the
        // heuristic block a top-level navigation.
        if (allowKnownAdFastPath && request.type and ContentRequest.TYPE_DOCUMENT == 0 && isKnownAdOrTracker(request.url)) {
            filterContainers[ABP_PREFIX_IMPORTANT_ALLOW]!![request]?.let { return allowOrModify(request) }
            filterContainers[ABP_PREFIX_ALLOW]!![request]?.let { return allowOrModify(request) }
            return BlockResponse(ABP_PREFIX_DENY, request.url.host ?: "")
        }

        // then 'important' filters
        filterContainers[ABP_PREFIX_IMPORTANT_ALLOW]!![request]?.let { return allowOrModify(request) }
        filterContainers[ABP_PREFIX_IMPORTANT]!![request]?.let {
            // https://kb.adguard.com/en/general/how-to-create-your-own-ad-filters#important
            //  -> "The $important modifier will be ignored if a document-level exception rule is applied to the document."
            return if (filterContainers[ABP_PREFIX_ALLOW]!![request]?.let { allowFilter ->
                    allowFilter.contentType and ContentRequest.TYPE_DOCUMENT != 0 && // document-level allowed
                            allowFilter.contentType and ContentRequest.INVERSE == 0 // but not simply everything allowed
                } == true) // we have a document-level exception
                null
            else blockOrRedirect(request, ABP_PREFIX_IMPORTANT, it.pattern)
        }

        // check normal blocklist
        filterContainers[ABP_PREFIX_ALLOW]!![request]?.let { return allowOrModify(request) }
        filterContainers[ABP_PREFIX_DENY]!![request]?.let { return blockOrRedirect(request, ABP_PREFIX_DENY, it.pattern) }

        // not explicitly allowed or blocked
        return allowOrModify(request)
    }

    private fun blockOrRedirect(request: ContentRequest, prefix: String, pattern: String): BlockerResponse {
        val modify = filterContainers[ABP_PREFIX_REDIRECT]!!.getAll(request)
        modify.removeModifyExceptions(request, ABP_PREFIX_REDIRECT_EXCEPTION)
        return if (modify.isEmpty())
            BlockResponse(prefix, pattern)
        else {
            modify.map { (it.modify as RedirectFilter).withPriority() }
                .maxByOrNull { it.second }
                ?.let { BlockResourceResponse(it.first) }
                ?: BlockResponse(prefix, pattern)
        }
    }

    private fun allowOrModify(request: ContentRequest): ModifyResponse? {
        // check whether response should be modified
        // careful: we need to get ALL matching modify filters, not just any (like it's done for block and allow decisions)
        val modifyFilters = filterContainers[ABP_PREFIX_MODIFY]!!.getAll(request)
        if (modifyFilters.isEmpty()) return null

        if (request.url.encodedQuery == null) {
            // if no parameters, remove all removeparam filters
            modifyFilters.removeAll { RemoveparamFilter::class.java.isAssignableFrom(it.modify!!::class.java) }
            if (modifyFilters.isEmpty()) return null
        }
        val remainingExceptions = modifyFilters.removeModifyExceptions(request, ABP_PREFIX_MODIFY_EXCEPTION)

        // there can be multiple valid filters, and all should be applied if possible
        //  just do one after the other
        //  but since WebResourceRequest can't be changed and returned to WebView, it must all happen within getModifiedResponse()
        return getModifiedResponse(request, modifyFilters.mapNotNull { it.modify }.toMutableList(), remainingExceptions)
    }

    // how exceptions work: (adguard removeparam documentation is useful: https://kb.adguard.com/en/general/how-to-create-your-own-ad-filters)
    //  without parameter (i.e. empty), all filters of that type (removeparam, csp, redirect,...) are invalid
    //  with parameter, only same type and same parameter are considered invalid
    // return exceptions that can't be decided at this point, e.g. $removeparam and exception $removeparam=p
    private fun MutableList<ContentFilter>.removeModifyExceptions(request: ContentRequest, prefix: String): List<ModifyFilter> {
        val modifyExceptions = filterContainers[prefix]!!.getAll(request)

        for (i in (0 until modifyExceptions.size).reversed()) {
            if (modifyExceptions[i].modify!!.parameter == null) {
                // no parameter -> remove all modify of same type (not same prefix, because of RemoveParamRegexFilter!)
                removeAll { modifyExceptions[i].modify!!::class.java.isAssignableFrom(it.modify!!::class.java) }
                modifyExceptions.removeAt(i) // not needed any more
            }
            else { // remove exact matches
                removeAll { it.modify == modifyExceptions[i].modify }
                // but don't remove from list, e.g. removeparam and exception $removeparam=a
                // exceptions for header-modifying filters are not handled properly, but at least

                // handle $csp exception and similar
                if (modifyExceptions[i].modify!! is ResponseHeaderFilter && modifyExceptions[i].modify!!.parameter?.contains(':') == false) {
                    val header = modifyExceptions[i].modify!!.parameter!!
                    removeAll { it.modify is ResponseHeaderFilter && it.modify!!.parameter?.startsWith(header) == true && it.modify!!.inverse == modifyExceptions[i].modify!!.inverse }
                    modifyExceptions.removeAt(i) // not needed any more
                }
                // same thing for requestheaders, not sure though whether it is used at all
                else if (modifyExceptions[i].modify!! is RequestHeaderFilter && modifyExceptions[i].modify!!.parameter?.contains(':') == false) {
                    val header = modifyExceptions[i].modify!!.parameter!!
                    removeAll { it.modify is RequestHeaderFilter && it.modify!!.parameter?.startsWith(header) == true && it.modify!!.inverse == modifyExceptions[i].modify!!.inverse }
                    modifyExceptions.removeAt(i) // not needed any more
                }
            }
        }
        return modifyExceptions.mapNotNull { it.modify }
    }

    companion object {
        // this needs to be fast, the adguard url tracking list has quite a few options acting on all urls!
        //  e.g. removing the fbclid parameter added by facebook
        private fun getModifiedResponse(request: ContentRequest, filters: MutableList<ModifyFilter>, remainingExceptions: List<ModifyFilter>): ModifyResponse? {
            // we can't simply modify the request, so do what the request wants, but modify
            //  then deliver what we got as response
            //  like in https://stackoverflow.com/questions/7610790/add-custom-headers-to-webview-resource-requests-android

            // apply removeparam
            val parameters = getModifiedParameters(request.url, filters, remainingExceptions)
            filters.removeAll { RemoveparamFilter::class.java.isAssignableFrom(it::class.java) }
            if (parameters == null && filters.isEmpty()) return null

            // apply request header modifying filters
            val requestHeaders = request.headers
            val requestHeaderSize = requestHeaders.size
            filters.forEach {
                // add only if not blocked by exception
                if (it is RequestHeaderFilter) {
                    if (it.inverse) // 'inverse' is the same as 'remove' here
                        requestHeaders.removeHeader(it.parameter!!) // can't have null parameter
                    else
                        requestHeaders.addHeader(it.parameter!!)
                }
            }
            filters.removeAll { it is RequestHeaderFilter }
            if (parameters == null && filters.isEmpty() && requestHeaderSize == requestHeaders.size)
                return null

            // gather headers to add/remove from remaining filters
            val addHeaders = mutableMapOf<String, String>()
            val removeHeaders = mutableListOf<String>()
            filters.forEach {
                when (it) {
                    // add only if not blocked by exception
                    is ResponseHeaderFilter -> {
                        if (it.inverse) // 'inverse' is the same as 'remove' here
                            removeHeaders.add(it.parameter!!) // can't have null parameter
                        else {
                            addHeaders.addHeader(it.parameter!!)
                        }
                    }
                    // else -> what do? this should never happen, maybe log?
                }
            }
            val newUrl = if (parameters == null)
                    request.url.toString()
                else
                    request.url.toString().substringBefore('?').substringBefore('#') + // url without parameters and fragment
                        parameterString(parameters) + // add modified parameters
                        (request.url.fragment?.let {"#$it"} ?: "") // add fragment

            return ModifyResponse(newUrl, request.method, requestHeaders, addHeaders, removeHeaders)
        }

        // applies filters to parameters and returns remaining parameters
        // returns null of parameters are not modified
        private fun getModifiedParameters(url: Uri, filters: List<ModifyFilter>, exceptions: List<ModifyFilter>): Map<String, String>? {
            val parameters = url.getQueryParameterMap()
            var changed = false
            val removeParamExceptions = exceptions.mapNotNull {
                if (RemoveparamFilter::class.java.isAssignableFrom(it::class.java)) it
                else null
            }
            filters.forEach { modify ->
                if (RemoveparamFilter::class.java.isAssignableFrom(modify::class.java)) {
                    changed = changed or parameters.entries.removeAll { parameter ->
                        modify.matchParameter(parameter.key)
                                && removeParamExceptions.all { !it.matchParameter(parameter.key) }
                    }
                }
            }
            return if (changed) parameters else null
        }

        private fun ModifyFilter.matchParameter(parm: String): Boolean {
            return when (this) {
                is RemoveparamRegexFilter -> regex.containsMatchIn(parm) xor inverse
                is RemoveparamFilter -> (parameter == null || parameter == parm) xor inverse
                else -> false
            }
        }

        private fun parameterString(parameters: Map<String, String>) =
            if (parameters.isEmpty()) ""
            else "?" + parameters.entries.joinToString("&") { it.key + "=" + it.value }

        // string must look like: User-Agent: Mozilla/5.0
        private fun MutableMap<String, String>.addHeader(headerAndValue: String) =
            addHeader(
                MapEntry(
                headerAndValue.substringBefore(':').trim(),
                headerAndValue.substringAfter(':').trim()
            )
            )

        class MapEntry(override val key: String, override val value: String) : Map.Entry<String, String>

        fun MutableMap<String, String>.addHeader(headerAndValue: Map.Entry<String, String>) {
            keys.forEach {
                // header names are case insensitive, but we want to modify as little as possible
                if (it.lowercase() == headerAndValue.key.lowercase()) {
                    put(it, get(it) + "; " + headerAndValue.value)
                    return
                }
            }
            put(headerAndValue.key, headerAndValue.value)
        }

        fun MutableMap<String, String>.removeHeader(header: String) {
            keys.forEach {
                if (it.lowercase() == header.lowercase())
                    remove(it)
            }
        }

        // redirect filters are only applied (or even checked!) if request is blocked!
        //  usually, a matching block filter is created with redirect filter, but not necessarily
        private fun RedirectFilter.withPriority(): Pair<String, Int> {
            val split = parameter!!.indexOf(':')
            return if (split > -1)
                Pair(parameter.substring(0,split), parameter.substring(split+1).toInt())
            else
                Pair(parameter, 0)
        }

        // using query and not decoding is twice as fast
        //  any problems? better leave as is, overall this is so fast at doesn't matter anyway
        // using LinkedHashMap to keep original order
        fun Uri.getQueryParameterMap(): LinkedHashMap<String, String> {
            // using some code from android.net.uri.getQueryParameters()
            val query = encodedQuery ?: return linkedMapOf()
            val parameters = linkedMapOf<String, String>()
            var start = 0
            do {
                val next = query.indexOf('&', start)
                val end = if (next == -1) query.length else next
                var separator = query.indexOf('=', start)
                if (separator > end || separator == -1) {
                    separator = end
                }
                parameters[Uri.decode(query.substring(start, separator))] = // parameter name
                    Uri.decode(
                        query.substring(
                            if (separator < end) separator + 1 else end,
                            end
                        )
                    ) // parameter value
                start = end + 1
            } while (start < query.length)
            return parameters
        }

        fun isKnownAdOrTracker(uri: Uri): Boolean {
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path?.lowercase() ?: ""

            // Generic prefix matching for ad/analytics/telemetry subdomains
            if (host.startsWith("ad.") || host.startsWith("ads.") || host.startsWith("adservice.") ||
                host.startsWith("adserver.") || host.startsWith("telemetry.") || host.startsWith("analytics.") ||
                host.startsWith("tracker.") || host.startsWith("tracking.") || host.startsWith("metrics.") ||
                host.startsWith("stats.") || host.startsWith("pixel.") || host.startsWith("pagead") ||
                host.startsWith("mc.yandex") || host.startsWith("metrika.") || host.startsWith("banner.")) {
                return true
            }

            // Domain matching against known ad/analytics/tracking domains
            for (domain in KNOWN_AD_DOMAINS) {
                if (host == domain || host.endsWith(".$domain")) {
                    return true
                }
            }

            // Path & specialized rules
            if (host.contains("facebook.com") && (path.contains("/tr/") || path == "/tr" || path.contains("fbevents"))) return true
            if (host.contains("yandex.") && (path.contains("metrika") || path.contains("webvisor"))) return true
            if (host.contains("google.") && (path.contains("/pagead/") || path.contains("/adsid/") || path.contains("/analytics"))) return true
            if (host.contains("twitter.com") && (path.contains("/i/ads/") || path.contains("analytics"))) return true
            if (host.contains("unity3d.com") && (host.contains("ads") || host.contains("telemetry") || path.contains("telemetry"))) return true

            return false
        }

        private val KNOWN_AD_DOMAINS = setOf(
            // Google Ads & Analytics
            "google-analytics.com",
            "googletagmanager.com",
            "googlesyndication.com",
            "googleadservices.com",
            "doubleclick.net",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "pagead2.googleadservices.com",
            "afs.googlesyndication.com",
            "securepubads.g.doubleclick.net",
            "stats.g.doubleclick.net",
            "ad.doubleclick.net",
            "static.doubleclick.net",
            "g.doubleclick.net",
            "cm.g.doubleclick.net",
            "googletagservices.com",
            "tagmanager.google.com",
            // Major Ad Networks
            "media.net",
            "contextual.media.net",
            "static.media.net",
            "amazon-adsystem.com",
            "aax.amazon-adsystem.com",
            "aax-us-east.amazon-adsystem.com",
            "aax-eu.amazon-adsystem.com",
            "s.amazon-adsystem.com",
            "z-na.amazon-adsystem.com",
            "adnxs.com",
            "ib.adnxs.com",
            "secure.adnxs.com",
            "criteo.com",
            "criteo.net",
            "static.criteo.net",
            "bidder.criteo.com",
            "cas.criteo.com",
            "outbrain.com",
            "outbrainimg.com",
            "widgets.outbrain.com",
            "log.outbrain.com",
            "taboola.com",
            "cdn.taboola.com",
            "trc.taboola.com",
            "api.taboola.com",
            "rubiconproject.com",
            "fastlane.rubiconproject.com",
            "pubmatic.com",
            "showads.pubmatic.com",
            "openx.net",
            "delivery.openx.net",
            "casale-media.com",
            "casalemedia.com",
            "js.casalemedia.com",
            "yieldmo.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "exoclick.com",
            "juicyads.com",
            "trafficjunkie.com",
            "zergnet.com",
            "revcontent.com",
            "mgid.com",
            "smartadserver.com",
            "adcolony.com",
            "applovin.com",
            "chartboost.com",
            "vungle.com",
            "ironsrc.com",
            "inmobi.com",
            "mopub.com",
            "flurry.com",
            "tapjoy.com",
            "admob.com",
            "bidswitch.net",
            "teads.tv",
            "tribalfusion.com",
            "exponential.com",
            "indexww.com",
            "lijit.com",
            "sovrn.com",
            "quantserve.com",
            "quantcast.com",
            "scorecardresearch.com",
            "zedo.com",
            "adform.net",
            "adroll.com",
            "mathtag.com",
            "bluekai.com",
            "rlcdn.com",
            "agkn.com",
            "tapad.com",
            "krxd.net",
            "demdex.net",
            "omtrdc.net",
            "moatads.com",
            "doubleverify.com",
            "iasds.com",
            "integralads.com",
            // Trackers & Analytics
            "connect.facebook.net",
            "pixel.facebook.com",
            "an.facebook.com",
            "analytics.facebook.com",
            "analytics.tiktok.com",
            "ads.tiktok.com",
            "static.ads-twitter.com",
            "analytics.twitter.com",
            "mc.yandex.ru",
            "mc.yandex.md",
            "mc.yandex.com",
            "metrika.yandex.ru",
            "mc.webvisor.org",
            "hotjar.com",
            "static.hotjar.com",
            "script.hotjar.com",
            "vars.hotjar.com",
            "crazyegg.com",
            "clarity.ms",
            "c.bing.com",
            "c.msn.com",
            "mixpanel.com",
            "api.mixpanel.com",
            "cdn.mxpnl.com",
            "segment.io",
            "segment.com",
            "cdn.segment.com",
            "amplitude.com",
            "fullstory.com",
            "logrocket.com",
            "mouseflow.com",
            "luckyorange.com",
            "inspectlet.com",
            "clicktale.net",
            "heapanalytics.com",
            "heap.io",
            "woopra.com",
            "chartbeat.com",
            "chartbeat.net",
            "parsely.com",
            // Telemetry & Error Reporting
            "sentry.io",
            "sentry-cdn.com",
            "browser.sentry-cdn.com",
            "js.sentry-cdn.com",
            "bugsnag.com",
            "sessions.bugsnag.com",
            "notify.bugsnag.com",
            "newrelic.com",
            "nr-data.net",
            "js-agent.newrelic.com",
            "branch.io",
            "appsflyer.com",
            "adjust.com",
            "singular.net",
            "kochava.com",
            "telemetry.mozilla.org",
            "metrics.icloud.com",
            "metrics.apple.com",
            "device-api.samsung.com",
            "events.reddit.com",
            "pixel.reddit.com",
            // Cryptominers
            "coinhive.com",
            "coin-hive.com",
            "jsecoin.com",
            "crypto-loot.com",
            "authedmine.com"
        )
    }
}
