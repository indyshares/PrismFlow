package com.example.engine

import com.example.data.model.OnlineSearchResult
import com.example.data.model.SearchPlatform
import com.example.data.model.SourcePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

/**
 * 100% Free & Open-Source Direct Platform Search Engine (Zero API Keys).
 * Queries the exact platform selected by the user via public JSON/InnerTube/Web endpoints:
 * - YouTube: youtubei/v1/search (WEB) + ytInitialData HTML fallback
 * - YouTube Music: music.youtube.com/youtubei/v1/search (WEB_REMIX)
 * - SoundCloud: api-v2.soundcloud.com/search/tracks (with dynamic public client_id discovery)
 * - Bilibili: api.bilibili.com/x/web-interface/search/type (with spi buvid3)
 * - PeerTube: sepiasearch.org/api/v1/search/videos
 * - Archive.org: archive.org/advancedsearch.php JSON API
 * - Open Web: html.duckduckgo.com + lite.duckduckgo.com
 */
object OpenSourceSearchEngine {
    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile
    private var cachedSoundCloudClientId: String? = null

    @Volatile
    private var cachedBilibiliBuvid3: String? = null

    suspend fun search(
        query: String,
        platform: SearchPlatform,
        limit: Int = 15
    ): Result<List<OnlineSearchResult>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Empty search query"))
        }
        val count = limit.coerceIn(1, 25)
        runCatching {
            when (platform) {
                SearchPlatform.YOUTUBE -> searchYouTube(cleanQuery, count)
                SearchPlatform.YOUTUBE_MUSIC -> searchYouTubeMusic(cleanQuery, count)
                SearchPlatform.SOUNDCLOUD -> searchSoundCloud(cleanQuery, count)
                SearchPlatform.BILIBILI -> searchBilibili(cleanQuery, count)
                SearchPlatform.PEERTUBE -> searchPeerTube(cleanQuery, count)
                SearchPlatform.ARCHIVE -> searchArchiveOrg(cleanQuery, count)
                SearchPlatform.WEB -> searchOpenWeb(cleanQuery, count)
            }
        }
    }

    private fun searchYouTube(query: String, limit: Int): List<OnlineSearchResult> {
        val apiRes = runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20250115.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("query", query)
            }.toString()
            val body = httpRequest(
                url = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
                method = "POST",
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Origin" to "https://www.youtube.com",
                    "Referer" to "https://www.youtube.com/"
                ),
                body = payload
            )
            parseYouTubeSearchJson(body, limit, asMusic = false)
        }.getOrNull().orEmpty()

        if (apiRes.isNotEmpty()) return apiRes

        // Fallback: parse ytInitialData directly from youtube.com/results HTML
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = httpRequest(
            url = "https://www.youtube.com/results?search_query=$encoded&hl=en",
            headers = mapOf("Referer" to "https://www.youtube.com/")
        )
        val initialData = extractBalancedJsonAssignment(html, "ytInitialData")
            ?: throw IllegalStateException("YouTube search data unavailable")
        return parseYouTubeSearchJson(initialData, limit, asMusic = false)
    }

    private fun searchYouTubeMusic(query: String, limit: Int): List<OnlineSearchResult> {
        val ytmRes = runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250115.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("query", query)
                // Prefer Songs shelf on YT Music while keeping general results if sparse
                put("params", "EgWKAQIIAWoKEAoQAxAEEAkQBQ%3D%3D")
            }.toString()
            val body = httpRequest(
                url = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
                method = "POST",
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Origin" to "https://music.youtube.com",
                    "Referer" to "https://music.youtube.com/"
                ),
                body = payload
            )
            parseYouTubeMusicSearchJson(body, limit)
        }.getOrNull().orEmpty()

        if (ytmRes.isNotEmpty()) return ytmRes

        // Unfiltered YT Music InnerTube query fallback (for live sessions/remixes/podcasts)
        val unfilteredRes = runCatching {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250115.01.00")
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("query", query)
            }.toString()
            val body = httpRequest(
                url = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
                method = "POST",
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Origin" to "https://music.youtube.com",
                    "Referer" to "https://music.youtube.com/"
                ),
                body = payload
            )
            parseYouTubeMusicSearchJson(body, limit)
        }.getOrNull().orEmpty()

        if (unfilteredRes.isNotEmpty()) return unfilteredRes

        // Final fallback: YouTube search scoped as YT Music watch links
        val encoded = URLEncoder.encode("$query official audio", "UTF-8")
        val html = httpRequest("https://www.youtube.com/results?search_query=$encoded&hl=en")
        val initialData = extractBalancedJsonAssignment(html, "ytInitialData") ?: return emptyList()
        return parseYouTubeSearchJson(initialData, limit, asMusic = true)
    }

    private fun searchSoundCloud(query: String, limit: Int): List<OnlineSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        var clientId = cachedSoundCloudClientId ?: discoverSoundCloudClientId()
        if (clientId.isNullOrBlank()) {
            throw IllegalStateException("SoundCloud public client ID unavailable")
        }

        val jsonText = try {
            httpRequest(
                url = "https://api-v2.soundcloud.com/search/tracks?q=$encoded&client_id=$clientId&limit=$limit&linked_partitioning=1&app_locale=en",
                headers = mapOf(
                    "Origin" to "https://soundcloud.com",
                    "Referer" to "https://soundcloud.com/"
                )
            )
        } catch (t: Throwable) {
            cachedSoundCloudClientId = null
            clientId = discoverSoundCloudClientId() ?: throw t
            httpRequest(
                url = "https://api-v2.soundcloud.com/search/tracks?q=$encoded&client_id=$clientId&limit=$limit&linked_partitioning=1&app_locale=en",
                headers = mapOf(
                    "Origin" to "https://soundcloud.com",
                    "Referer" to "https://soundcloud.com/"
                )
            )
        }
        return parseSoundCloudSearchJson(jsonText, limit)
    }

    private fun discoverSoundCloudClientId(): String? {
        val homeHtml = runCatching {
            httpRequest("https://soundcloud.com/discover", headers = mapOf("Accept" to "text/html"))
        }.getOrNull() ?: return null

        val scriptUrls = Regex("""https://a-v2\.sndcdn\.com/assets/[^"'\s]+\.js""")
            .findAll(homeHtml)
            .map { it.value }
            .toList()
            .distinct()

        for (scriptUrl in scriptUrls.asReversed().take(5)) {
            val js = runCatching { httpRequest(scriptUrl) }.getOrNull() ?: continue
            val match = Regex("""client_id\s*:\s*["']([A-Za-z0-9]{20,40})["']""").find(js)
                ?: Regex("""client_id=([A-Za-z0-9]{20,40})""").find(js)
            val cid = match?.groupValues?.getOrNull(1)
            if (!cid.isNullOrBlank()) {
                cachedSoundCloudClientId = cid
                return cid
            }
        }
        return null
    }

    private fun searchBilibili(query: String, limit: Int): List<OnlineSearchResult> {
        val buvid3 = cachedBilibiliBuvid3 ?: fetchBilibiliBuvid3()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val headers = buildMap {
            put("Referer", "https://search.bilibili.com/all?keyword=$encoded")
            put("Origin", "https://search.bilibili.com")
            if (!buvid3.isNullOrBlank()) {
                put("Cookie", "buvid3=$buvid3;")
            }
        }
        val body = httpRequest(
            url = "https://api.bilibili.com/x/web-interface/search/type?search_type=video&keyword=$encoded&page=1&page_size=$limit",
            headers = headers
        )
        val parsed = parseBilibiliSearchJson(body, limit)
        if (parsed.isEmpty()) {
            cachedBilibiliBuvid3 = null
        }
        return parsed
    }

    private fun fetchBilibiliBuvid3(): String? {
        val resp = runCatching {
            httpRequest(
                url = "https://api.bilibili.com/x/frontend/finger/spi",
                headers = mapOf("Referer" to "https://www.bilibili.com/")
            )
        }.getOrNull() ?: return null
        val b3 = runCatching {
            JSONObject(resp).optJSONObject("data")?.optString("b_3")?.takeIf { it.isNotBlank() }
        }.getOrNull()
        if (b3 != null) cachedBilibiliBuvid3 = b3
        return b3
    }

    private fun searchPeerTube(query: String, limit: Int): List<OnlineSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val body = httpRequest(
            url = "https://sepiasearch.org/api/v1/search/videos?search=$encoded&count=$limit&sort=-match",
            headers = mapOf("Accept" to "application/json")
        )
        return parsePeerTubeSearchJson(body, limit)
    }

    private fun searchArchiveOrg(query: String, limit: Int): List<OnlineSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://archive.org/advancedsearch.php" +
            "?q=($encoded)+AND+mediatype:(movies+OR+audio)" +
            "&fl[]=identifier,title,creator,mediatype,downloads" +
            "&rows=$limit&page=1&output=json"
        val body = httpRequest(url, headers = mapOf("Accept" to "application/json"))
        return parseArchiveSearchJson(body, limit)
    }

    private fun searchOpenWeb(query: String, limit: Int): List<OnlineSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = runCatching {
            httpRequest(
                url = "https://html.duckduckgo.com/html/?q=$encoded",
                method = "POST",
                headers = mapOf(
                    "Content-Type" to "application/x-www-form-urlencoded",
                    "Referer" to "https://html.duckduckgo.com/"
                ),
                body = "q=$encoded&kl=wt-wt"
            )
        }.getOrNull()

        val primary = if (!html.isNullOrBlank()) parseDuckDuckGoHtml(html, limit) else emptyList()
        if (primary.isNotEmpty()) return primary

        val liteHtml = httpRequest(
            url = "https://lite.duckduckgo.com/lite/?q=$encoded",
            headers = mapOf("Referer" to "https://lite.duckduckgo.com/")
        )
        return parseDuckDuckGoHtml(liteHtml, limit)
    }

    // ---- Pure JSON / HTML Parsers (Internal for Direct JVM Unit Testing) ----

    internal fun parseYouTubeSearchJson(jsonText: String, limit: Int, asMusic: Boolean): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        val results = mutableListOf<OnlineSearchResult>()
        val seenIds = HashSet<String>()

        fun collect(node: Any?) {
            if (results.size >= limit || node == null) return
            when (node) {
                is JSONObject -> {
                    val vr = node.optJSONObject("videoRenderer")
                    if (vr != null) {
                        val videoId = vr.optString("videoId").trim()
                        if (videoId.isNotBlank() && seenIds.add(videoId)) {
                            val title = extractYtText(vr.optJSONObject("title")).trim()
                            if (title.isNotBlank()) {
                                val uploader = extractYtText(vr.optJSONObject("ownerText"))
                                    .ifBlank { extractYtText(vr.optJSONObject("shortBylineText")) }
                                    .ifBlank { extractYtText(vr.optJSONObject("longBylineText")) }
                                    .ifBlank { if (asMusic) "YT Music" else "YouTube" }
                                val lengthStr = extractYtText(vr.optJSONObject("lengthText"))
                                val durationSec = parseDurationTextToSeconds(lengthStr)
                                val views = extractYtText(vr.optJSONObject("shortViewCountText"))
                                    .ifBlank { extractYtText(vr.optJSONObject("viewCountText")) }
                                val thumbs = vr.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                                val thumbUrl = extractBestThumbnail(thumbs)
                                    ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                val watchUrl = if (asMusic) {
                                    "https://music.youtube.com/watch?v=$videoId"
                                } else {
                                    "https://www.youtube.com/watch?v=$videoId"
                                }
                                results += OnlineSearchResult(
                                    id = videoId,
                                    title = title,
                                    url = watchUrl,
                                    uploader = uploader,
                                    durationSec = durationSec,
                                    thumbnailUrl = thumbUrl,
                                    platform = SourcePlatform.detect(watchUrl),
                                    viewCountText = views
                                )
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext() && results.size < limit) {
                        val k = keys.next()
                        if (k != "videoRenderer") {
                            collect(node.opt(k))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        if (results.size >= limit) break
                        collect(node.opt(i))
                    }
                }
            }
        }

        collect(root)
        return results
    }

    internal fun parseYouTubeMusicSearchJson(jsonText: String, limit: Int): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        val results = mutableListOf<OnlineSearchResult>()
        val seenIds = HashSet<String>()

        fun extractMusicVideoId(item: JSONObject): String {
            item.optJSONObject("playlistItemData")?.optString("videoId")?.trim()
                ?.takeIf { it.isNotBlank() }?.let { return it }

            item.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")?.trim()
                ?.takeIf { it.isNotBlank() }?.let { return it }

            val flexCols = item.optJSONArray("flexColumns")
            if (flexCols != null) {
                for (i in 0 until flexCols.length()) {
                    val runs = flexCols.optJSONObject(i)
                        ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                        ?.optJSONObject("text")
                        ?.optJSONArray("runs") ?: continue
                    for (j in 0 until runs.length()) {
                        val vid = runs.optJSONObject(j)
                            ?.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("watchEndpoint")
                            ?.optString("videoId")?.trim()
                        if (!vid.isNullOrBlank()) return vid
                    }
                }
            }
            return ""
        }

        fun collect(node: Any?) {
            if (results.size >= limit || node == null) return
            when (node) {
                is JSONObject -> {
                    val item = node.optJSONObject("musicResponsiveListItemRenderer")
                    if (item != null) {
                        val videoId = extractMusicVideoId(item)
                        if (videoId.isNotBlank() && seenIds.add(videoId)) {
                            val flexCols = item.optJSONArray("flexColumns")
                            val title = flexCols?.optJSONObject(0)
                                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                                ?.optJSONObject("text")
                                ?.let(::extractYtText)
                                ?.trim()
                                .orEmpty()
                            if (title.isNotBlank()) {
                                val metaText = flexCols?.optJSONObject(1)
                                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                                    ?.optJSONObject("text")
                                    ?.let(::extractYtText)
                                    ?.trim()
                                    .orEmpty()
                                val metaParts = metaText.split("•").map { it.trim() }.filter { it.isNotBlank() }
                                val durationPart = metaParts.lastOrNull {
                                    Regex("""^\d{1,2}:\d{2}(?::\d{2})?$""").matches(it)
                                }.orEmpty()
                                val uploader = metaParts
                                    .firstOrNull { p ->
                                        !p.equals("Song", ignoreCase = true) &&
                                            !p.equals("Video", ignoreCase = true) &&
                                            p != durationPart
                                    } ?: "YT Music"

                                val thumbs = item.optJSONObject("thumbnail")
                                    ?.optJSONObject("musicThumbnailRenderer")
                                    ?.optJSONObject("thumbnail")
                                    ?.optJSONArray("thumbnails")
                                val thumbUrl = extractBestThumbnail(thumbs)
                                    ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                                val watchUrl = "https://music.youtube.com/watch?v=$videoId"
                                results += OnlineSearchResult(
                                    id = "ytm_$videoId",
                                    title = title,
                                    url = watchUrl,
                                    uploader = uploader,
                                    durationSec = parseDurationTextToSeconds(durationPart),
                                    thumbnailUrl = thumbUrl,
                                    platform = SourcePlatform.detect(watchUrl)
                                )
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext() && results.size < limit) {
                        val k = keys.next()
                        if (k != "musicResponsiveListItemRenderer") {
                            collect(node.opt(k))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        if (results.size >= limit) break
                        collect(node.opt(i))
                    }
                }
            }
        }

        collect(root)
        return results
    }

    internal fun parseSoundCloudSearchJson(jsonText: String, limit: Int): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("collection") ?: return emptyList()
        val results = mutableListOf<OnlineSearchResult>()
        for (i in 0 until arr.length()) {
            if (results.size >= limit) break
            val item = arr.optJSONObject(i) ?: continue
            val url = item.optString("permalink_url").trim()
            val title = item.optString("title").trim()
            if (url.isBlank() || title.isBlank()) continue
            val uploader = item.optJSONObject("user")?.optString("username")?.takeIf { it.isNotBlank() }
                ?: "SoundCloud"
            val durationSec = (item.optLong("duration", 0L) / 1000L).coerceAtLeast(0L)
            val rawArt = item.optString("artwork_url").trim().ifBlank {
                item.optJSONObject("user")?.optString("avatar_url").orEmpty().trim()
            }
            val thumb = rawArt.takeIf { it.startsWith("http") }?.replace("-large.", "-t500x500.")
            val plays = item.optLong("playback_count", 0L)
            val id = item.optString("id").ifBlank { "sc_${url.hashCode()}" }
            results += OnlineSearchResult(
                id = id,
                title = title,
                url = url,
                uploader = uploader,
                durationSec = durationSec,
                thumbnailUrl = thumb,
                platform = SourcePlatform.SOUNDCLOUD,
                viewCountText = formatViewCount(plays, "plays")
            )
        }
        return results
    }

    internal fun parseBilibiliSearchJson(jsonText: String, limit: Int): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        if (root.optInt("code", 0) != 0) return emptyList()
        val arr = root.optJSONObject("data")?.optJSONArray("result") ?: return emptyList()
        val results = mutableListOf<OnlineSearchResult>()
        for (i in 0 until arr.length()) {
            if (results.size >= limit) break
            val item = arr.optJSONObject(i) ?: continue
            val bvid = item.optString("bvid").trim()
            val arcurl = item.optString("arcurl").trim()
            val url = when {
                bvid.isNotBlank() -> "https://www.bilibili.com/video/$bvid"
                arcurl.startsWith("http") -> arcurl
                else -> ""
            }
            val title = cleanHtmlText(item.optString("title"))
            if (url.isBlank() || title.isBlank()) continue
            val uploader = item.optString("author").trim().ifBlank { "Bilibili" }
            val durationSec = parseDurationTextToSeconds(item.optString("duration"))
            val rawPic = item.optString("pic").trim()
            val thumb = when {
                rawPic.startsWith("//") -> "https:$rawPic"
                rawPic.startsWith("http") -> rawPic
                else -> null
            }
            val plays = item.optLong("play", 0L)
            results += OnlineSearchResult(
                id = bvid.ifBlank { "bili_${url.hashCode()}" },
                title = title,
                url = url,
                uploader = uploader,
                durationSec = durationSec,
                thumbnailUrl = thumb,
                platform = SourcePlatform.BILIBILI,
                viewCountText = formatViewCount(plays, "views")
            )
        }
        return results
    }

    internal fun parsePeerTubeSearchJson(jsonText: String, limit: Int): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("data") ?: return emptyList()
        val results = mutableListOf<OnlineSearchResult>()
        for (i in 0 until arr.length()) {
            if (results.size >= limit) break
            val item = arr.optJSONObject(i) ?: continue
            val title = item.optString("name").trim()
            val url = item.optString("url").trim()
            if (title.isBlank() || !url.startsWith("http")) continue
            val uploader = item.optJSONObject("channel")?.optString("displayName")?.takeIf { it.isNotBlank() }
                ?: item.optJSONObject("account")?.optString("displayName")?.takeIf { it.isNotBlank() }
                ?: "PeerTube"
            val durationSec = item.optLong("duration", 0L).coerceAtLeast(0L)
            val thumb = item.optString("thumbnailUrl").trim().takeIf { it.startsWith("http") }
                ?: item.optString("previewPath").trim().takeIf { it.startsWith("http") }
            val views = item.optLong("views", 0L)
            val id = item.optString("uuid").ifBlank { "pt_${url.hashCode()}" }
            results += OnlineSearchResult(
                id = id,
                title = title,
                url = url,
                uploader = uploader,
                durationSec = durationSec,
                thumbnailUrl = thumb,
                platform = SourcePlatform.PEERTUBE,
                viewCountText = formatViewCount(views, "views")
            )
        }
        return results
    }

    internal fun parseArchiveSearchJson(jsonText: String, limit: Int): List<OnlineSearchResult> {
        val root = JSONObject(jsonText)
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val results = mutableListOf<OnlineSearchResult>()
        for (i in 0 until docs.length()) {
            if (results.size >= limit) break
            val doc = docs.optJSONObject(i) ?: continue
            val identifier = doc.optString("identifier").trim()
            if (identifier.isBlank()) continue
            val title = optStringOrFirstArrayItem(doc, "title").ifBlank { identifier }
            val creator = optStringOrFirstArrayItem(doc, "creator").ifBlank { "Archive.org" }
            val downloads = doc.optLong("downloads", 0L)
            results += OnlineSearchResult(
                id = "arc_$identifier",
                title = title,
                url = "https://archive.org/details/$identifier",
                uploader = creator,
                durationSec = 0L,
                thumbnailUrl = "https://archive.org/services/img/$identifier",
                platform = SourcePlatform.ARCHIVE,
                viewCountText = formatViewCount(downloads, "views")
            )
        }
        return results
    }

    internal fun parseDuckDuckGoHtml(html: String, limit: Int): List<OnlineSearchResult> {
        val results = mutableListOf<OnlineSearchResult>()
        val seenUrls = HashSet<String>()

        // Matches both html.duckduckgo.com (<a class="result__a" href="...">) and lite.duckduckgo.com (<a class='result-link' href="...">)
        val anchorRegex = Regex(
            """<a\b[^>]*class\s*=\s*["'][^"']*(?:result__a|result-link)[^"']*["'][^>]*href\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val altAnchorRegex = Regex(
            """<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*class\s*=\s*["'][^"']*(?:result__a|result-link)[^"']*["'][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        val allMatches = anchorRegex.findAll(html).toList() + altAnchorRegex.findAll(html).toList()
        for (m in allMatches) {
            if (results.size >= limit) break
            val rawHref = decodeHtmlEntities(m.groupValues[1].trim())
            val resolvedUrl = resolveDuckDuckGoHref(rawHref) ?: continue
            if (!seenUrls.add(resolvedUrl)) continue
            val title = cleanHtmlText(m.groupValues[2])
            if (title.isBlank()) continue
            val host = runCatching { URL(resolvedUrl).host.removePrefix("www.") }.getOrDefault("Web")
            results += OnlineSearchResult(
                id = "web_${resolvedUrl.hashCode()}",
                title = title,
                url = resolvedUrl,
                uploader = host,
                durationSec = 0L,
                thumbnailUrl = null,
                platform = SourcePlatform.detect(resolvedUrl)
            )
        }
        return results
    }

    internal fun resolveDuckDuckGoHref(rawHref: String): String? {
        val trimmed = rawHref.trim()
        if (trimmed.isBlank()) return null
        val uddgMatch = Regex("""[?&]uddg=([^&]+)""").find(trimmed)
        val decoded = if (uddgMatch != null) {
            runCatching { URLDecoder.decode(uddgMatch.groupValues[1], "UTF-8") }.getOrNull()
        } else {
            when {
                trimmed.startsWith("//") -> "https:$trimmed"
                trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                else -> null
            }
        }
        return decoded?.takeIf {
            (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) &&
                !it.contains("duckduckgo.com/y.js")
        }
    }

    internal fun extractBalancedJsonAssignment(html: String, varName: String): String? {
        val idx = html.indexOf(varName)
        if (idx < 0) return null
        val eqIdx = html.indexOf('=', idx + varName.length)
        if (eqIdx < 0) return null
        val startBrace = html.indexOf('{', eqIdx)
        if (startBrace < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in startBrace until html.length) {
            val c = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return html.substring(startBrace, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    internal fun parseDurationTextToSeconds(text: String): Long {
        val clean = text.trim()
        if (clean.isBlank() || !clean.any { it.isDigit() }) return 0L
        val parts = clean.split(':').mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            1 -> parts[0].coerceAtLeast(0L)
            2 -> (parts[0] * 60L + parts[1]).coerceAtLeast(0L)
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]).coerceAtLeast(0L)
            else -> 0L
        }
    }

    private fun extractYtText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun extractBestThumbnail(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        val url = arr.optJSONObject(arr.length() - 1)?.optString("url")?.trim().orEmpty()
        return when {
            url.startsWith("//") -> "https:$url"
            url.startsWith("http") -> url
            else -> null
        }
    }

    private fun optStringOrFirstArrayItem(obj: JSONObject, key: String): String {
        val arr = obj.optJSONArray(key)
        if (arr != null && arr.length() > 0) {
            val parts = (0 until minOf(arr.length(), 3))
                .mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            if (parts.isNotEmpty()) return parts.joinToString(", ")
        }
        return obj.optString(key).trim().takeUnless { it == "null" }.orEmpty()
    }

    private fun formatViewCount(count: Long, suffix: String): String = when {
        count >= 1_000_000L -> String.format("%.1fM %s", count / 1_000_000.0, suffix)
        count >= 1_000L -> String.format("%.1fK %s", count / 1_000.0, suffix)
        count > 0L -> "$count $suffix"
        else -> ""
    }

    private fun cleanHtmlText(raw: String): String {
        val noTags = raw.replace(Regex("<[^>]+>"), "")
        return decodeHtmlEntities(noTags).replace(Regex("\\s+"), " ").trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
    }

    private fun httpRequest(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: String? = null
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", DESKTOP_USER_AGENT)
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9,th;q=0.8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                val bytes = body.toByteArray(Charsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
                outputStream.use { it.write(bytes) }
            }
        }
        try {
            val code = conn.responseCode
            val rawStream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val encoding = conn.contentEncoding?.lowercase().orEmpty()
            val text = rawStream?.let { stream ->
                (if (encoding.contains("gzip")) GZIPInputStream(stream) else stream)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from ${URL(url).host}")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
