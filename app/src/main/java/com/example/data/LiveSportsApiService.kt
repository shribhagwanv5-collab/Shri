package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit

data class LiveCricketMatch(
    val id: String,
    val leagueName: String,
    val shortName: String,
    val matchTitle: String,
    val teamA: String,
    val scoreA: String,
    val teamB: String,
    val scoreB: String,
    val statusLabel: String,
    val statusDetail: String,
    val venue: String,
    val isLive: Boolean,
    val isToday: Boolean = false,
    val state: String // "in", "pre", "post"
)

data class LiveFootballMatch(
    val id: String,
    val leagueName: String,
    val matchTitle: String,
    val teamA: String,
    val scoreA: String,
    val teamB: String,
    val scoreB: String,
    val clock: String,
    val isLive: Boolean
)

object LiveSportsApiService {
    private const val ESPN_CRICKET_HEADER_URL =
        "https://site.web.api.espn.com/apis/v2/scoreboard/header?sport=cricket"
    private const val CRICINFO_RSS_URL =
        "https://static.cricinfo.com/rss/livescores.xml"
    private const val ESPN_FOOTBALL_URL =
        "https://site.api.espn.com/apis/site/v2/sports/soccer/eng.1/scoreboard"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLiveCricketMatches(): Result<List<LiveCricketMatch>> = withContext(Dispatchers.IO) {
        try {
            val primary = fetchFromEspnCricketHeader()
            if (primary.isNotEmpty()) {
                return@withContext Result.success(primary)
            }
            val rssFallback = fetchFromCricinfoRss()
            if (rssFallback.isNotEmpty()) {
                return@withContext Result.success(rssFallback)
            }
            Result.failure(IllegalStateException("No live cricket feed data returned"))
        } catch (e: Exception) {
            try {
                val rssFallback = fetchFromCricinfoRss()
                if (rssFallback.isNotEmpty()) {
                    Result.success(rssFallback)
                } else {
                    Result.failure(e)
                }
            } catch (_: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun fetchLiveFootballMatches(): Result<List<LiveFootballMatch>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(ESPN_FOOTBALL_URL)
                .header("User-Agent", "ANGPT-MINING/2.5")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Empty football feed"))
                }
                val root = JSONObject(body)
                val leagueName = root.optJSONArray("leagues")
                    ?.optJSONObject(0)
                    ?.optString("name", "Premier League")
                    ?: "Premier League"
                val events = root.optJSONArray("events")
                val parsed = mutableListOf<LiveFootballMatch>()
                if (events != null) {
                    for (i in 0 until events.length()) {
                        val ev = events.optJSONObject(i) ?: continue
                        val id = ev.optString("id", "fb_$i")
                        val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                        val comps = comp.optJSONArray("competitors") ?: continue
                        if (comps.length() < 2) continue
                        val c0 = comps.optJSONObject(0) ?: continue
                        val c1 = comps.optJSONObject(1) ?: continue
                        val team0 = c0.optJSONObject("team")
                        val team1 = c1.optJSONObject("team")
                        val abbr0 = team0?.optString("abbreviation", "HOME") ?: "HOME"
                        val abbr1 = team1?.optString("abbreviation", "AWAY") ?: "AWAY"
                        val score0 = c0.optString("score", "0").ifBlank { "0" }
                        val score1 = c1.optString("score", "0").ifBlank { "0" }
                        val statusObj = comp.optJSONObject("status")
                        val typeObj = statusObj?.optJSONObject("type")
                        val state = typeObj?.optString("state", "pre") ?: "pre"
                        val shortDetail = typeObj?.optString("shortDetail", "Live") ?: "Live"
                        val title = ev.optString("shortName", "$abbr0 vs $abbr1")
                        parsed.add(
                            LiveFootballMatch(
                                id = id,
                                leagueName = leagueName,
                                matchTitle = title,
                                teamA = abbr0,
                                scoreA = score0,
                                teamB = abbr1,
                                scoreB = score1,
                                clock = shortDetail,
                                isLive = state == "in"
                            )
                        )
                    }
                }
                val sorted = parsed.sortedByDescending { if (it.isLive) 1 else 0 }
                Result.success(sorted)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchFromEspnCricketHeader(): List<LiveCricketMatch> {
        val request = Request.Builder()
            .url(ESPN_CRICKET_HEADER_URL)
            .header("User-Agent", "ANGPT-MINING/2.5")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()

            val root = JSONObject(body)
            val sports = root.optJSONArray("sports") ?: return emptyList()
            if (sports.length() == 0) return emptyList()
            val leagues = sports.optJSONObject(0)?.optJSONArray("leagues") ?: return emptyList()

            val matches = mutableListOf<LiveCricketMatch>()
            for (li in 0 until leagues.length()) {
                val league = leagues.optJSONObject(li) ?: continue
                val leagueName = league.optString("name", "Cricket Live").ifBlank { "Cricket Live" }
                val events = league.optJSONArray("events") ?: continue
                for (ei in 0 until events.length()) {
                    val ev = events.optJSONObject(ei) ?: continue
                    val competitors = ev.optJSONArray("competitors") ?: continue
                    if (competitors.length() < 2) continue

                    val cA = competitors.optJSONObject(0) ?: continue
                    val cB = competitors.optJSONObject(1) ?: continue

                    val teamA = cA.optString("abbreviation", cA.optString("displayName", "T1")).ifBlank { "T1" }
                    val teamB = cB.optString("abbreviation", cB.optString("displayName", "T2")).ifBlank { "T2" }
                    val scoreA = cA.optString("score", "Yet to bat").ifBlank { "Yet to bat" }
                    val scoreB = cB.optString("score", "Yet to bat").ifBlank { "Yet to bat" }

                    val state = ev.optString("status", "pre").lowercase()
                    val fullStatus = ev.optJSONObject("fullStatus")
                    val summary = ev.optString("summary", "").ifBlank {
                        fullStatus?.optString("summary", "Scheduled") ?: "Scheduled"
                    }
                    val longSummary = fullStatus?.optString("longSummary", "").orEmpty()
                    val description = ev.optString("description", "").orEmpty()
                    val detail = when {
                        longSummary.isNotBlank() -> longSummary
                        description.isNotBlank() -> description
                        else -> summary
                    }
                    val venue = ev.optString("location", "")
                    val shortName = ev.optString("shortName", "$teamA v $teamB")
                    val matchName = ev.optString("name", "$teamA vs $teamB")
                    val isLive = state == "in"
                    val eventDateStr = ev.optString("date", "")
                    val isTodayEvent = isLive || isDateTodayLocal(eventDateStr)

                    matches.add(
                        LiveCricketMatch(
                            id = ev.optString("id", "cric_${li}_$ei"),
                            leagueName = leagueName,
                            shortName = shortName,
                            matchTitle = matchName,
                            teamA = teamA,
                            scoreA = scoreA,
                            teamB = teamB,
                            scoreB = scoreB,
                            statusLabel = if (isLive && summary.equals("Live", ignoreCase = true)) "LIVE" else summary.uppercase(),
                            statusDetail = detail,
                            venue = venue,
                            isLive = isLive,
                            isToday = isTodayEvent,
                            state = state
                        )
                    )
                }
            }

            // Strictly show LIVE or TODAY's matches — exclude yesterday ("post" from past days) and future days
            val liveOrTodayActive = matches.filter { it.isLive || (it.isToday && it.state != "post") }
            val todayOnly = if (liveOrTodayActive.isNotEmpty()) liveOrTodayActive else matches.filter { it.isToday }

            return todayOnly.sortedWith(
                compareByDescending<LiveCricketMatch> { priorityScore(it) }
                    .thenBy { it.leagueName }
            )
        }
    }

    private fun isDateTodayLocal(isoDate: String): Boolean {
        if (isoDate.isBlank()) return false
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in patterns) {
            try {
                val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                if (pattern.endsWith("'Z'")) {
                    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(isoDate.trim()) ?: continue
                val eventCal = java.util.Calendar.getInstance().apply { time = parsed }
                val nowCal = java.util.Calendar.getInstance()
                return eventCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                    eventCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR)
            } catch (_: Exception) {
                // Try next date format
            }
        }
        return false
    }

    private fun priorityScore(m: LiveCricketMatch): Int {
        var score = when {
            m.isLive || m.state == "in" -> 10_000
            m.isToday && m.state == "pre" -> 3_000
            m.isToday -> 500
            else -> 0
        }
        val text = "${m.leagueName} ${m.matchTitle}".lowercase()
        if ("india" in text || "ind" in m.shortName.lowercase() || "ipl" in text) score += 80
        if ("tour of" in text || "world cup" in text || "asia cup" in text || "t20i" in text || "odi" in text || "bbl" in text || "psl" in text) {
            score += 40
        }
        return score
    }

    private fun fetchFromCricinfoRss(): List<LiveCricketMatch> {
        val request = Request.Builder()
            .url(CRICINFO_RSS_URL)
            .header("User-Agent", "ANGPT-MINING/2.5")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val xml = response.body?.string().orEmpty()
            if (xml.isBlank()) return emptyList()

            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            val results = mutableListOf<LiveCricketMatch>()
            var inItem = false
            var currentTag = ""
            var title = ""
            var desc = ""
            var idx = 0

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name
                        if (currentTag == "item") {
                            inItem = true
                            title = ""
                            desc = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            when (currentTag) {
                                "title" -> title += parser.text
                                "description" -> desc += parser.text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && inItem) {
                            val clean = title.trim().replace("  ", " ")
                            val parts = clean.split(" v ")
                            val left = parts.getOrNull(0)?.trim().orEmpty()
                            val right = parts.getOrNull(1)?.trim().orEmpty()
                            val isLive = clean.contains("*")
                            results.add(
                                LiveCricketMatch(
                                    id = "rss_${idx++}",
                                    leagueName = "ESPNcricinfo Live Feed",
                                    shortName = clean,
                                    matchTitle = clean.replace("*", "").trim(),
                                    teamA = left.substringBefore(" ").ifBlank { "Team A" },
                                    scoreA = left,
                                    teamB = right.substringBefore(" ").ifBlank { "Team B" },
                                    scoreB = right,
                                    statusLabel = if (isLive) "LIVE" else "SCORE",
                                    statusDetail = desc.trim().ifBlank { clean },
                                    venue = "",
                                    isLive = isLive,
                                    isToday = isLive,
                                    state = if (isLive) "in" else "post"
                                )
                            )
                            inItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
            // Only return currently LIVE matches from RSS so yesterday's completed games never appear
            return results.filter { it.isLive }.take(15)
        }
    }
}
