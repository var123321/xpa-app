package apex.browser.ui.ios.home

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * LazyGrid item keys must be unique across the whole grid, otherwise Compose throws
 * `IllegalArgumentException: Key "…" was already used` and the home screen dies.
 *
 * [siteTileKey] is `"${group.id}:$index"`, so uniqueness rests on the *group ids*: the same
 * domain may legitimately appear twice (a curated pack and a hand-made group can both contain
 * YouTube) and that must not collide, while two groups sharing an id always will.
 *
 * Scope note: the shipped fixtures ([initialGroups], [curatedCommunityPacks]) take a `Context`
 * for their localised names, so covering them here would need Robolectric — which is pinned to
 * 4.4 in this module and cannot read Java 17 bytecode (see app/build.gradle). They are exercised
 * on device instead; these tests pin the rule the fixtures must satisfy.
 */
class SiteTileKeyTest {

    private fun group(id: String, vararg domains: String) = SiteGroup(
        id = id,
        name = id,
        emoji = "A",
        color = Color(0xFF000000),
        sites = domains.map { QuickAccessSite(it, "https://$it", it, Color(0xFF000000)) }
    )

    private fun gridKeys(vararg groups: SiteGroup): List<String> =
        groups.flatMap { group -> group.sites.indices.map { siteTileKey(group, it) } }

    @Test
    fun keyIsGroupIdPlusPosition() {
        val g = group("media", "youtube.com", "twitch.tv")
        assertEquals("media:0", siteTileKey(g, 0))
        assertEquals("media:1", siteTileKey(g, 1))
    }

    @Test
    fun distinctGroupIdsProduceDistinctKeys() {
        val keys = gridKeys(
            group("media", "youtube.com", "twitch.tv"),
            group("anime", "crunchyroll.com"),
            group("social", "x.com")
        )
        assertEquals(keys.toString(), keys.distinct(), keys)
    }

    @Test
    fun theSameDomainTwiceInOneGroupDoesNotCollide() {
        // Reachable from the shipped data: a pack can repeat a site, and users add duplicates.
        val keys = gridKeys(group("media", "youtube.com", "youtube.com"))
        assertEquals(listOf("media:0", "media:1"), keys)
    }

    @Test
    fun theSameDomainInTwoGroupsDoesNotCollide() {
        // A curated pack and a hand-made group both containing YouTube is normal.
        val keys = gridKeys(
            group("pack_movies", "youtube.com"),
            group("pack_tv", "youtube.com")
        )
        assertEquals(keys.toString(), keys.distinct(), keys)
    }

    @Test
    fun duplicateGroupIdsWouldCollide() {
        // Not a bug to fix by changing the key: installing or importing the same group twice must
        // instead be prevented, because a positional key is unique by construction only while the
        // ids are. This canary fails loudly if the key is ever rebuilt around the domain.
        val a = siteTileKey(group("pack_movies", "youtube.com"), 0)
        val b = siteTileKey(group("pack_movies", "netflix.com"), 0)
        assertEquals("same id, same position -> same key", a, b)
        assertNotEquals(siteTileKey(group("pack_movies", "x"), 0), siteTileKey(group("pack_movies", "x"), 1))
    }
}