/*
 * The contents of this file are subject to the Common Public Attribution License Version 1.0.
 * (the "License"); you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * https://github.com/Slion/Apex/blob/main/LICENSE.CPAL-1.0
 *
 * The Original Code is Apex.
 * All Rights Reserved.
 */

package apex.browser.search.engine

import apex.browser.R

/**
 * The Perplexity AI answer engine.
 */
class PerplexitySearch : BaseSearchEngine(
    "file:///android_asset/perplexity.png",
    "https://www.perplexity.ai/search?q=",
    R.string.search_engine_perplexity
)
