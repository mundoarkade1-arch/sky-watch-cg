package com.skywatch.cg.data.radar

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class RadarRemoteSourceTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchesSnapshotFromConfiguredEndpoint() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"now":1793827327001,"ac":[{"hex":"abc123","lat":-20.4,"lon":-54.5}]}"""
            )
        )
        val source = RadarRemoteSource(server.url("/radar").toString(), OkHttpClient())

        val snapshot = source.fetchSnapshot()
        val request = server.takeRequest()

        assertEquals("/radar", request.path)
        assertEquals("SkyWatchCG/1.0 (app pessoal)", request.getHeader("User-Agent"))
        assertEquals(1793827327001L, snapshot.observedAtMillis)
        assertEquals("abc123", snapshot.aircraft.single().icaoHex)
    }

    @Test
    fun reportsUnsuccessfulHttpResponse() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        val source = RadarRemoteSource(server.url("/radar").toString(), OkHttpClient())

        val error = assertThrows(IOException::class.java) {
            runBlocking { source.fetchSnapshot() }
        }

        assertEquals("Fontes indisponíveis: teste: Fonte ADS-B respondeu HTTP 503", error.message)
    }

    @Test
    fun failsOverAfterRateLimit() = runBlocking {
        serve("/one" to MockResponse().setResponseCode(429), "/two" to MockResponse().setBody("""{"now":1793827327001,"ac":[]}"""))
        val source = RadarRemoteSource(
            endpoints = listOf(
                RadarEndpoint("primeira", server.url("/one").toString()),
                RadarEndpoint("segunda", server.url("/two").toString())
            ),
            client = OkHttpClient()
        )

        val snapshot = source.fetchSnapshot()

        assertEquals("segunda", snapshot.sourceName)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun mergesAircraftFromAllSourcesKeepingFreshestPosition() = runBlocking {
        serve(
            "/a" to MockResponse().setBody("""{"now":2000,"ac":[{"hex":"aaa","lat":-20.4,"lon":-54.5,"seen_pos":30},{"hex":"bbb","lat":-20.4,"lon":-54.5}]}"""),
            "/b" to MockResponse().setBody("""{"now":1000,"ac":[{"hex":"aaa","lat":-20.41,"lon":-54.51,"seen_pos":2},{"hex":"ccc","lat":-20.4,"lon":-54.5}]}""")
        )
        val source = RadarRemoteSource(
            endpoints = listOf(
                RadarEndpoint("a", server.url("/a").toString()),
                RadarEndpoint("b", server.url("/b").toString())
            ),
            client = OkHttpClient()
        )

        val snapshot = source.fetchSnapshot()

        assertEquals(setOf("aaa", "bbb", "ccc"), snapshot.aircraft.map { it.icaoHex }.toSet())
        assertEquals(2.0, snapshot.aircraft.first { it.icaoHex == "aaa" }.secondsSincePosition!!, 0.001)
        assertEquals(2000L, snapshot.observedAtMillis)
        assertEquals("a+b", snapshot.sourceName)
    }

    private fun serve(vararg responses: Pair<String, MockResponse>) {
        val byPath = responses.toMap()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = byPath.getValue(request.path!!)
        }
    }

    @Test
    fun respectsRetryAfterCooldownUsingFakeClock() = runBlocking {
        var now = 1_000L
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "60"))
        server.enqueue(MockResponse().setBody("""{"now":1793827327001,"ac":[]}"""))
        val source = RadarRemoteSource(
            endpoints = listOf(RadarEndpoint("fonte", server.url("/radar").toString())),
            client = OkHttpClient(),
            clockMillis = { now },
            wait = {}
        )

        assertThrows(RadarUnavailableException::class.java) { runBlocking { source.fetchSnapshot() } }
        assertThrows(RadarUnavailableException::class.java) { runBlocking { source.fetchSnapshot() } }
        assertEquals(1, server.requestCount)
        now += 60_000L
        source.fetchSnapshot()
        assertEquals(2, server.requestCount)
    }

    @Test
    fun enforcesOneSecondMinimumBetweenRequestsToSameEndpoint() = runBlocking {
        var now = 1_000L
        val waits = mutableListOf<Long>()
        repeat(2) { server.enqueue(MockResponse().setBody("""{"now":1793827327001,"ac":[]}""")) }
        val source = RadarRemoteSource(
            endpoints = listOf(RadarEndpoint("fonte", server.url("/radar").toString())),
            client = OkHttpClient(),
            clockMillis = { now },
            wait = { millis -> waits += millis; now += millis }
        )

        source.fetchSnapshot()
        source.fetchSnapshot()

        assertEquals(listOf(1_000L), waits)
        assertEquals(2, server.requestCount)
    }
}
