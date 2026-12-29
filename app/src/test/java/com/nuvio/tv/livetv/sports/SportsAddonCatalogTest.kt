package com.nuvio.tv.livetv.sports

import com.nuvio.tv.data.remote.api.AddonApi
import com.nuvio.tv.data.remote.dto.CatalogResponseDto
import com.nuvio.tv.data.remote.dto.MetaPreviewDto
import com.nuvio.tv.data.remote.dto.StreamDto
import com.nuvio.tv.data.remote.dto.StreamResponseDto
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.CatalogExtra
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.repository.AddonRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import retrofit2.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SportsAddonCatalogTest {
    /** From an add-on's 120 streams for this game on Dec 28, 2026: its first twelve, then some of the later ones. */
    @Test fun `the game's own feeds are kept when an add-on lists more than twelve`() = runBlocking {
        val first = listOf(
            "NBA: Timberwolves vs Nuggets", "Timberwolves vs Nuggets", "Denver Nuggets vs Minnesota Timberwolves",
            "USA 24/7 | DOCTOR WHO", "USA 24/7 | WHO KILLED SARA?", "USA 24/7 | TARONGA: WHO'S WHO IN THE ZOO",
            "LA: ESPN", "CA: SPORTSNET WEST", "CA: SPORTSNET ONTARIO", "CA: SPORTSNET PACIFIC", "MEX: ESPN 2",
            "USA: CBS SALT LAKE CITY KUTV"
        ).map { "1080P" to it }
        val late = listOf(
            "720P" to "USA NBA 04: Minnesota Timberwolves vs Denver…", "720P" to "UK: VIP ESPN",
            "720P" to "USA: NBA DENVER NUGGETS", "360P" to "USA: NBA MINNESOTA TIMBERWOLVES", "2160P" to "CA| SPORTSNET ONE 4K")
        val kept = liveOf(listOf(first + late)).map { it.channel.key.substringAfterLast(':').toInt() }
        // The six that name a team, then the first others; still in the add-on's order. The 4K one names no team.
        assertEquals((0..8) + listOf(12, 14, 15), kept)
    }

    @Test fun `the game's own feed in a second listing isn't lost behind a full first one`() = runBlocking {
        val live = liveOf(listOf(List(12) { "1080P" to "Feed $it" }, listOf("720P" to "Timberwolves vs Nuggets")))
        assertEquals(12, live.size)
        assertEquals("720P · Live · Timberwolves vs Nuggets", live.last().channel.name)
    }

    @Test fun `twelve streams or fewer stay as the add-on listed them`() = runBlocking {
        val live = liveOf(listOf(listOf("480P" to "One", "1080P" to "Two", "720P" to "Three")))
        assertEquals(listOf("480P · Live · One", "1080P · Live · Two", "720P · Live · Three"), live.map { it.channel.name })
    }

    /** What the app keeps for a live game that an add-on lists once per entry of [listings] (quality to title). */
    private suspend fun liveOf(listings: List<List<Pair<String, String>>>): List<ChannelMatch> {
        val base = "https://sports.example.invalid"
        fun side(name: String, city: String, home: Boolean) = Side(
            TeamInfo("nba", name, name, "$city $name", name.take(3), city, null, null, null), null, null, false, home)
        val game = SportsEvent("game", "nba", System.currentTimeMillis(), true, GameState.LIVE,
            "Minnesota Timberwolves at Denver Nuggets", null, null,
            side("Timberwolves", "Minnesota", false), side("Nuggets", "Denver", true))
        val addon = Addon(id = "fixture", name = "Fixture", version = "1", description = null, logo = null, baseUrl = base,
            catalogs = listOf(CatalogDescriptor(ContentType.TV, "sport", "live", "Live")), types = emptyList(), resources = emptyList())
        val installed = mockk<AddonRepository>()
        every { installed.getInstalledAddons() } returns flowOf(listOf(addon))
        val api = mockk<AddonApi>()
        val metas = listings.indices.map { MetaPreviewDto(id = "g$it", type = "sport", name = "Denver Nuggets vs Minnesota Timberwolves") }
        coEvery { api.getCatalog("$base/catalog/sport/live.json") } returns Response.success(CatalogResponseDto(metas))
        listings.forEachIndexed { g, rows ->
            val streams = rows.mapIndexed { i, (quality, title) -> StreamDto(name = "$quality · Live", title = title, url = "$base/$g/$i.m3u8") }
            coEvery { api.getStreams("$base/stream/sport/g$g.json") } returns Response.success(StreamResponseDto(streams))
        }
        return SportsAddonSource(mockk(), api, installed).findLive(game)
    }

    @Test fun `a finished game requests replay by default and only an explicit live lookup returns the broadcast`() = runBlocking {
        val base = "https://sports.example.invalid"
        val game = SportsEvent("game", "nfl", System.currentTimeMillis(), true, GameState.POST,
            "North Owls vs South Bears", null, "Final", null, null)
        val catalogs = listOf("live", "replays").map { id -> CatalogDescriptor(ContentType.TV, "sport", id, id) }
        val addon = Addon(id = "fixture", name = "Fixture", version = "1", description = null, logo = null,
            baseUrl = base, catalogs = catalogs, types = emptyList(), resources = emptyList())
        val installed = mockk<AddonRepository>()
        every { installed.getInstalledAddons() } returns flowOf(listOf(addon))
        val api = mockk<AddonApi>()
        for (id in listOf("live", "replays")) {
            val meta = MetaPreviewDto(id = id, type = "sport", name = game.title)
            coEvery { api.getCatalog("$base/catalog/sport/$id.json") } returns Response.success(CatalogResponseDto(listOf(meta)))
            val stream = StreamDto(name = id, url = "$base/$id.m3u8")
            coEvery { api.getStreams("$base/stream/sport/$id.json") } returns Response.success(StreamResponseDto(listOf(stream)))
        }
        val source = SportsAddonSource(mockk(), api, installed)
        val ordinary = source.find(game)
        assertEquals(listOf("$base/replays.m3u8"), ordinary.vod.map { it.channel.url })
        assertTrue(ordinary.live.isEmpty())
        coVerify(exactly = 0) { api.getCatalog("$base/catalog/sport/live.json") }

        val requested = source.findLive(game)
        assertEquals(listOf("$base/live.m3u8"), requested.map { it.channel.url })
        coVerify(exactly = 1) { api.getStreams("$base/stream/sport/replays.json") }
    }

    @Test fun `no sources notices allow search and a later retry without probing a placeholder`() = runBlocking {
        val base = "https://sports.example.invalid"
        val game = SportsEvent("game", "basketball/mens-college-basketball", System.currentTimeMillis(),
            true, GameState.LIVE, "Duke at Texas Tech", null, null, null, null)
        val catalog = CatalogDescriptor(ContentType.TV, "sport", "live", "Live", listOf(CatalogExtra("search")))
        val addon = Addon(id = "fixture", name = "Fixture", version = "1", description = null, logo = null,
            baseUrl = base, catalogs = listOf(catalog), types = emptyList(), resources = emptyList())
        val installed = mockk<AddonRepository>()
        every { installed.getInstalledAddons() } returns flowOf(listOf(addon))
        val api = mockk<AddonApi>()
        val listed = MetaPreviewDto(id = "listed", type = "sport", name = game.title)
        val alternate = listed.copy(id = "alternate")
        coEvery { api.getCatalog("$base/catalog/sport/live.json") } returns Response.success(CatalogResponseDto(listOf(listed)))
        coEvery { api.getCatalog("$base/catalog/sport/live/search=Duke%20at%20Texas%20Tech.json") } returns
            Response.success(CatalogResponseDto(listOf(listed, alternate)))
        val notices = listOf(
            StreamDto(name = "No Sources Exist", url = "$base/info"),
            StreamDto(title = "No sources have been scheduled for this event", url = "$base/notice"),
            StreamDto(description = "  NO STREAMS AVAILABLE", url = "$base/message")
        )
        val stream = StreamDto(name = "Game feed", url = "$base/live.m3u8")
        coEvery { api.getStreams("$base/stream/sport/listed.json") } returns Response.success(StreamResponseDto(notices))
        coEvery { api.getStreams("$base/stream/sport/alternate.json") } returnsMany listOf(
            Response.success(StreamResponseDto(notices)), Response.success(StreamResponseDto(notices + stream))
        )
        val source = SportsAddonSource(mockk(), api, installed)
        assertTrue(source.find(game).live.isEmpty())
        assertEquals(listOf(stream.url), source.find(game).live.map { it.channel.url })
        coVerify(exactly = 2) { api.getStreams("$base/stream/sport/listed.json") }
        coVerify(exactly = 2) { api.getStreams("$base/stream/sport/alternate.json") }
    }

    @Test fun `links to web pages are not channels and the game is asked for again`() = runBlocking {
        val base = "https://sports.example.invalid"
        val game = SportsEvent("game", "basketball/nba", System.currentTimeMillis(), true, GameState.LIVE,
            "North Owls vs South Bears", null, null, null, null)
        val catalog = CatalogDescriptor(ContentType.TV, "sport", "live", "Live")
        val addon = Addon(id = "fixture", name = "Fixture", version = "1", description = null, logo = null,
            baseUrl = base, catalogs = listOf(catalog), types = emptyList(), resources = emptyList())
        val installed = mockk<AddonRepository>()
        every { installed.getInstalledAddons() } returns flowOf(listOf(addon))
        val api = mockk<AddonApi>()
        val meta = MetaPreviewDto(id = "listed", type = "sport", name = game.title)
        coEvery { api.getCatalog("$base/catalog/sport/live.json") } returns Response.success(CatalogResponseDto(listOf(meta)))
        val notices = listOf(
            StreamDto(name = "Scheduled · 3 sources", url = "$base/health"),
            StreamDto(name = "Please reinstall the addon", url = "$base/abc/Configure/?from=player"),
            StreamDto(name = "Locked feed · Upgrade to watch", url = "https://www.example.invalid"),
            StreamDto(name = "A sale", url = "https://shop.example.invalid/")
        )
        val feeds = listOf(
            StreamDto(name = "Game feed", url = "$base/m3u/1/live.m3u8?token=a/health"),
            StreamDto(name = "Path feed", url = "$base/health/live.ts")
        )
        coEvery { api.getStreams("$base/stream/sport/listed.json") } returnsMany listOf(
            Response.success(StreamResponseDto(notices)), Response.success(StreamResponseDto(notices + feeds))
        )
        val source = SportsAddonSource(mockk(), api, installed)
        assertTrue(source.find(game).live.isEmpty())
        assertEquals(feeds.map { it.url }, source.find(game).live.map { it.channel.url })
    }

    @Test fun `long stream names end on a whole part and lose no dots to the picture size`() = runBlocking {
        val base = "https://sports.example.invalid"
        val game = SportsEvent("game", "basketball/nba", System.currentTimeMillis(), true, GameState.LIVE,
            "North Owls vs South Bears", null, null, null, null)
        val catalog = CatalogDescriptor(ContentType.TV, "sport", "live", "Live")
        val addon = Addon(id = "fixture", name = "Fixture", version = "1", description = null, logo = null,
            baseUrl = base, catalogs = listOf(catalog), types = emptyList(), resources = emptyList())
        val installed = mockk<AddonRepository>()
        every { installed.getInstalledAddons() } returns flowOf(listOf(addon))
        val api = mockk<AddonApi>()
        val meta = MetaPreviewDto(id = "listed", type = "sport", name = game.title)
        coEvery { api.getCatalog("$base/catalog/sport/live.json") } returns Response.success(CatalogResponseDto(listOf(meta)))
        val stream = StreamDto(name = "Feed (Strong) · US : ONE", url = "$base/live.m3u8",
            title = "1280x720 · Stereo · ~7.2 Mbps · Feed (Strong) · small delay")
        coEvery { api.getStreams("$base/stream/sport/listed.json") } returns Response.success(StreamResponseDto(listOf(stream)))
        val name = SportsAddonSource(mockk(), api, installed).find(game).live.single().channel.name
        assertEquals("Feed (Strong) · US : ONE · 1280x720 · Stereo · ~7.2 Mbps", name)
        assertEquals("Feed (Strong) · US : ONE · Stereo · ~7.2 Mbps", ChannelNameTags.withoutQualityWords(name))
    }

    private fun rank(id: String, name: String, sport: Sport, league: List<String>, days: Int?) =
        SportsAddonSource.catalogRank(id, name, sport, league.map { SportsAddonSource.words(it) }, days)

    @Test
    fun `date with no time is read`() {
        val nov8 = SportsAddonSource.parseDay(listOf("Status: Replay (Nov 8, 2026)"))
        assertNotNull(nov8)
        assertEquals(nov8, SportsAddonSource.parseDay(listOf("AMERICAN_FOOTBALL • Nov 8, 2026")))
        assertEquals(nov8, SportsAddonSource.parseDay(listOf("8 November 2026")))
        assertEquals(nov8, SportsAddonSource.parseDay(listOf("2026-11-08")))
        assertNull(SportsAddonSource.parseDay(listOf("League: NFL")))
    }

    @Test
    fun `american football lists are not soccer lists`() {
        assertEquals(setOf(Sport.AMERICAN_FOOTBALL), SportsAddonSource.sportsNamed(" nuvio sports replays american football nfl replays "))
        assertEquals(setOf(Sport.FOOTBALL), SportsAddonSource.sportsNamed(" nuvio sports replays football premier league "))
        assertEquals(-1, rank("nuvio_sports_replays_football", "⚽ All Football Replays", Sport.AMERICAN_FOOTBALL, listOf("NFL"), 7))
        assertEquals(-1, rank("nuvio_sports_replays_american_football", "All American Football Replays", Sport.FOOTBALL, listOf("Premier League", "EPL"), 7))
    }

    @Test
    fun `the game's own league list comes first, and day lists that can't hold it are skipped`() {
        val nfl = listOf("NFL", "NFL")
        val league = rank("nuvio_sports_replays_american_football_nfl", "🏈 NFL Replays", Sport.AMERICAN_FOOTBALL, nfl, 7)
        val all = rank("nuvio_sports_replays_american_football", "All American Football Replays", Sport.AMERICAN_FOOTBALL, nfl, 7)
        val week = rank("nuvio_sports_replays_american_football_this_week", "📅 This Week's Games", Sport.AMERICAN_FOOTBALL, nfl, 7)
        assertTrue(league > week && week > all && all >= 0)
        assertEquals(-1, rank("nuvio_sports_replays_american_football_today", "📅 Today's Games", Sport.AMERICAN_FOOTBALL, nfl, 7))
        assertEquals(-1, rank("nuvio_sports_replays_american_football_yesterday", "📅 Yesterday's Games", Sport.AMERICAN_FOOTBALL, nfl, 7))
        assertTrue(rank("nuvio_sports_replays_american_football_older", "📅 Older Games", Sport.AMERICAN_FOOTBALL, nfl, 7) > all)
        // Another league's own list goes after the sport's general list.
        assertTrue(rank("nuvio_sports_replays_football_premier_league", "Premier League Replays", Sport.FOOTBALL, listOf("La Liga", "LaLiga"), 3) <
            rank("nuvio_sports_replays_football", "⚽ All Football Replays", Sport.FOOTBALL, listOf("La Liga", "LaLiga"), 3))
    }
}
