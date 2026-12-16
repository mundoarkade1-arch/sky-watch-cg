package com.skywatch.cg.data.radar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class RadarEndpoint(val name: String, val url: String, val minIntervalMillis: Long = 1_000L)

class RadarUnavailableException(val retryAfterSeconds: Long?, details: String) :
    IOException("Fontes indisponíveis: $details")

private class RadarHttpException(
    val statusCode: Int,
    val retryAfterMillis: Long?,
    message: String
) : IOException(message)

private class EndpointResult(val snapshot: RadarSnapshot? = null, val failure: String? = null)

private class EndpointState {
    var lastRequestMillis = 0L
    var cooldownUntilMillis = 0L
    var nextBackoffMillis = 60_000L
    fun resetAfterSuccess() {
        cooldownUntilMillis = 0L
        nextBackoffMillis = 60_000L
    }
}

class RadarRemoteSource(
    private val endpoints: List<RadarEndpoint> = DEFAULT_ENDPOINTS,
    private val client: OkHttpClient = DEFAULT_CLIENT,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val wait: suspend (Long) -> Unit = { delay(it) }
) {
    constructor(url: String, client: OkHttpClient) : this(
        endpoints = listOf(RadarEndpoint("teste", url)), client = client
    )

    private val state = ConcurrentHashMap<String, EndpointState>()

    /** Consulta todas as fontes ao mesmo tempo e junta as aeronaves: cada fonte enxerga receptores diferentes. */
    suspend fun fetchSnapshot(): RadarSnapshot = coroutineScope {
        val results = endpoints.map { endpoint -> async(Dispatchers.IO) { query(endpoint) } }.awaitAll()
        val snapshots = results.mapNotNull { it.snapshot }
        if (snapshots.isNotEmpty()) return@coroutineScope mergeSnapshots(snapshots)
        val now = clockMillis()
        val retryAt = state.values.map { it.cooldownUntilMillis }.filter { it > now }.minOrNull()
        val seconds = retryAt?.let { ((it - now) + 999L) / 1000L }
        throw RadarUnavailableException(seconds, results.mapNotNull { it.failure }.joinToString("; "))
    }

    private suspend fun query(endpoint: RadarEndpoint): EndpointResult {
        val endpointState = state.getOrPut(endpoint.name) { EndpointState() }
        val now = clockMillis()
        if (endpointState.cooldownUntilMillis > now) return EndpointResult(failure = "${endpoint.name} em cooldown")
        val sinceLastRequest = now - endpointState.lastRequestMillis
        // Fontes com cota diária são puladas (sem travar as outras) até o intervalo vencer.
        if (endpoint.minIntervalMillis > MIN_REQUEST_INTERVAL_MILLIS &&
            endpointState.lastRequestMillis != 0L && sinceLastRequest < endpoint.minIntervalMillis
        ) return EndpointResult(failure = "${endpoint.name} aguardando intervalo")
        if (endpointState.lastRequestMillis != 0L && sinceLastRequest < MIN_REQUEST_INTERVAL_MILLIS) {
            wait(MIN_REQUEST_INTERVAL_MILLIS - sinceLastRequest)
        }
        endpointState.lastRequestMillis = clockMillis()
        return try {
            val snapshot = request(endpoint)
            endpointState.resetAfterSuccess()
            EndpointResult(snapshot = snapshot.copy(sourceName = endpoint.name))
        } catch (error: RadarHttpException) {
            if (error.statusCode == HTTP_TOO_MANY_REQUESTS) {
                val cooldown = error.retryAfterMillis ?: endpointState.nextBackoffMillis
                endpointState.cooldownUntilMillis = clockMillis() + cooldown
                endpointState.nextBackoffMillis = (cooldown * 2).coerceAtMost(MAX_COOLDOWN_MILLIS)
            }
            EndpointResult(failure = "${endpoint.name}: ${error.message}")
        } catch (error: IOException) {
            EndpointResult(failure = "${endpoint.name}: ${error.message ?: "falha de rede"}")
        }
    }

    /** Mesma aeronave em várias fontes: fica a posição mais recente. */
    private fun mergeSnapshots(snapshots: List<RadarSnapshot>): RadarSnapshot = RadarSnapshot(
        observedAtMillis = snapshots.maxOf { it.observedAtMillis },
        aircraft = snapshots.flatMap { it.aircraft }.groupBy { it.icaoHex }.values
            .map { group -> group.minBy { it.secondsSincePosition ?: Double.MAX_VALUE } },
        sourceName = snapshots.joinToString("+") { it.sourceName }
    )

    private fun request(endpoint: RadarEndpoint): RadarSnapshot {
        val request = Request.Builder().url(endpoint.url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val retryAfter = response.header("Retry-After")?.toLongOrNull()
                    ?.takeIf { it >= 0L }?.times(1000L)
                throw RadarHttpException(response.code, retryAfter, "Fonte ADS-B respondeu HTTP ${response.code}")
            }
            val body = response.body?.string() ?: throw IOException("Fonte ADS-B retornou resposta vazia")
            // Aceita "aircraft" no lugar de "ac" e horário em segundos no lugar de milissegundos.
            val snapshot = RadarSnapshotParser.parse(
                body.replaceFirst("\"aircraft\":", "\"ac\":"), CENTER_LATITUDE, CENTER_LONGITUDE
            )
            val time = snapshot.observedAtMillis
            return if (time in 1_000_000_000L..99_999_999_999L) snapshot.copy(observedAtMillis = time * 1000) else snapshot
        }
    }

    companion object {
        const val CENTER_LATITUDE = -20.4686
        const val CENTER_LONGITUDE = -54.6724
        const val RANGE_NAUTICAL_MILES = 50
        const val USER_AGENT = "SkyWatchCG/1.0 (app pessoal)"
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val MIN_REQUEST_INTERVAL_MILLIS = 1_000L
        const val MAX_COOLDOWN_MILLIS = 5 * 60 * 1_000L
        const val DEFAULT_URL = "https://api.adsb.lol/v2/point/$CENTER_LATITUDE/$CENTER_LONGITUDE/$RANGE_NAUTICAL_MILES"
        // airplanes.live saiu: passou a responder 403 para quem não tem antena cadastrada.
        val DEFAULT_ENDPOINTS = listOf(
            RadarEndpoint("adsb.fi", "https://opendata.adsb.fi/api/v2/lat/$CENTER_LATITUDE/lon/$CENTER_LONGITUDE/dist/$RANGE_NAUTICAL_MILES"),
            RadarEndpoint("adsb.lol", DEFAULT_URL, minIntervalMillis = 3 * 60_000L)
        )
        private val DEFAULT_CLIENT = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS).build()
    }
}
