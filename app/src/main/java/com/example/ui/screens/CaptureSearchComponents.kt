package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AudioCodecPref
import com.example.data.model.AudioContainer
import com.example.data.model.AudioPostProcessMode
import com.example.data.model.DownloadMode
import com.example.data.model.OnlineSearchResult
import com.example.data.model.ResolutionPref
import com.example.data.model.SearchPlatform
import com.example.data.model.VideoCodecPref
import com.example.data.model.VideoContainer
import com.example.data.model.formatDuration
import com.example.engine.CookieBridge
import com.example.engine.MidiInstrumentPreset
import com.example.ui.CaptureConfigState
import com.example.ui.OnlineSearchUiState
import com.example.ui.SearchSurfaceMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGradientButton
import com.example.ui.components.PlatformBadge
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnlineSearchHeaderCard(
    searchState: OnlineSearchUiState,
    segColors: SegmentedButtonColors,
    compact: Boolean,
    onSearchPlatformSelect: (SearchPlatform) -> Unit,
    onSearchSurfaceChange: (SearchSurfaceMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRunOnlineSearch: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    LiquidGlassCard(
        cornerRadius = if (compact) 22.dp else 26.dp,
        highlightAccent = extras.accentSecondary,
        contentPadding = if (compact) PaddingValues(horizontal = 12.dp, vertical = 10.dp) else PaddingValues(16.dp)
    ) {
        if (!compact) {
            Text(
                text = lStr(R.string.search_platform_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchPlatform.entries.forEach { platform ->
                val selected = searchState.selectedPlatform == platform
                FilterChip(
                    selected = selected,
                    onClick = { onSearchPlatformSelect(platform) },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                        selectedBorderColor = extras.accentPrimary
                    ),
                    label = { Text(platform.displayName) }
                )
            }
        }

        // Surface Toggle: Open Search vs Built-in WebView Browser
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_surface_toggle")
        ) {
            SearchSurfaceMode.entries.forEachIndexed { idx, surface ->
                val selected = searchState.surfaceMode == surface
                SegmentedButton(
                    selected = selected,
                    onClick = { onSearchSurfaceChange(surface) },
                    enabled = true,
                    shape = SegmentedButtonDefaults.itemShape(idx, SearchSurfaceMode.entries.size),
                    colors = segColors,
                    icon = {
                        Icon(
                            imageVector = if (surface == SearchSurfaceMode.SEARCH_FEED) Icons.Rounded.Search else Icons.Rounded.Language,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("search_surface_${surface.name.lowercase()}")
                ) {
                    Text(
                        text = if (surface == SearchSurfaceMode.SEARCH_FEED) lStr(R.string.search_surface_feed) else lStr(R.string.search_surface_browser),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Only show the native Search field in Open Search mode (Built-in Browser uses the site's own search bar)
        if (searchState.surfaceMode == SearchSurfaceMode.SEARCH_FEED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_query_field"),
                    shape = RoundedCornerShape(999.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onRunOnlineSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.72f else 0.90f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.56f else 0.80f),
                        focusedBorderColor = extras.accentPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    placeholder = {
                        Text(
                            text = lStr(R.string.search_input_hint_platform, searchState.selectedPlatform.displayName),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        if (searchState.query.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    }
                )

                FilledSearchGoButton(
                    isSearching = searchState.isSearching,
                    onClick = onRunOnlineSearch
                )
            }
        }
    }
}

private class TouchFriendlyWebView(context: Context) : WebView(context) {
    init {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        isScrollbarFadingEnabled = true
        scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        when (event?.actionMasked) {
            MotionEvent.ACTION_DOWN -> parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.onTouchEvent(event)
    }
}

private class PrismFlowBrowserBridge(
    private val hostView: View,
    private val onToggleItem: (url: String, title: String, thumb: String?) -> Unit,
    private val onActiveMedia: (url: String, title: String, thumb: String?) -> Unit
) {
    @JavascriptInterface
    fun toggleResult(url: String?, title: String?, thumb: String?) {
        val cleanUrl = url?.trim().orEmpty()
        if (!cleanUrl.startsWith("http")) return
        hostView.post {
            onToggleItem(cleanUrl, title?.trim().orEmpty(), thumb?.trim()?.takeIf { it.startsWith("http") })
        }
    }

    @JavascriptInterface
    fun onActiveMedia(url: String?, title: String?, thumb: String?) {
        val cleanUrl = url?.trim().orEmpty()
        if (!cleanUrl.startsWith("http")) return
        hostView.post {
            onActiveMedia(cleanUrl, title?.trim().orEmpty(), thumb?.trim()?.takeIf { it.startsWith("http") })
        }
    }
}

private fun canonicalBrowserUrlKey(url: String): String {
    val trimmed = url.trim()
    val ytWatch = Regex("""[?&]v=([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)
    if (!ytWatch.isNullOrBlank()) return "yt:$ytWatch"
    val ytShort = Regex("""(?:youtu\.be|youtube\.com/shorts|youtube\.com/live)/([A-Za-z0-9_-]{6,})""").find(trimmed)?.groupValues?.getOrNull(1)
    if (!ytShort.isNullOrBlank()) return "yt:$ytShort"
    return trimmed.substringBefore('#').trimEnd('/')
}

private fun looksLikeDirectMediaPage(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains("/watch") ||
        lower.contains("/shorts/") ||
        lower.contains("/live/") ||
        lower.contains("/video/") ||
        lower.contains("/w/") ||
        lower.contains("/details/") ||
        lower.contains("youtu.be/") ||
        (lower.contains("soundcloud.com/") && lower.substringAfter("soundcloud.com/").trim('/').contains('/'))
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
internal fun BuiltInMediaBrowserCard(
    targetUrl: String,
    pageTitle: String,
    activeMediaUrl: String?,
    activeMediaTitle: String?,
    activeMediaThumb: String?,
    stagedUrls: Set<String>,
    onPageChanged: (String, String) -> Unit,
    onActiveMediaDetected: (String?, String?, String?) -> Unit,
    onToggleStagedItem: (String, String, String?) -> Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalLiquidExtras.current

    val currentOnPageChanged by rememberUpdatedState(onPageChanged)
    val currentOnActiveMedia by rememberUpdatedState(onActiveMediaDetected)
    val currentOnToggleItem by rememberUpdatedState(onToggleStagedItem)

    val stagedKeys = remember(stagedUrls) { stagedUrls.map(::canonicalBrowserUrlKey).toSet() }
    val currentCandidateUrl = remember(activeMediaUrl, targetUrl) {
        activeMediaUrl?.takeIf { it.startsWith("http") }
            ?: targetUrl.takeIf { looksLikeDirectMediaPage(it) }
    }
    val isCurrentInList = currentCandidateUrl != null && canonicalBrowserUrlKey(currentCandidateUrl) in stagedKeys

    val webView = remember {
        TouchFriendlyWebView(context).apply {
            isNestedScrollingEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            isVerticalScrollBarEnabled = true
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
            }
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            @Suppress("DEPRECATION")
            settings.databaseEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.mediaPlaybackRequiresUserGesture = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

            addJavascriptInterface(
                PrismFlowBrowserBridge(
                    hostView = this,
                    onToggleItem = { url, title, thumb ->
                        currentOnToggleItem(url, title, thumb)
                    },
                    onActiveMedia = { url, title, thumb ->
                        currentOnActiveMedia(url, title, thumb)
                    }
                ),
                "PrismFlowBridge"
            )

            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val cur = view?.url.orEmpty()
                    if (cur.isNotBlank()) currentOnPageChanged(cur, title.orEmpty())
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieBridge.flushWebViewCookiesAsync()
                    if (!url.isNullOrBlank()) {
                        currentOnPageChanged(url, view?.title.orEmpty())
                    }
                    view?.let(::injectMediaSelectionScript)
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    if (!url.isNullOrBlank()) {
                        currentOnPageChanged(url, view?.title.orEmpty())
                    }
                    view?.let(::injectMediaSelectionScript)
                }
            }
        }
    }

    LaunchedEffect(targetUrl) {
        if (webView.url != targetUrl && targetUrl.startsWith("http")) {
            webView.loadUrl(targetUrl)
        }
    }

    // Keep injected "+ List / ✓" pill states in the webpage synchronized with stagedUrls
    LaunchedEffect(stagedKeys) {
        val json = JSONArray(stagedKeys.toList()).toString()
        webView.evaluateJavascript(
            "window.__prismSyncSelection && window.__prismSyncSelection($json);",
            null
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieBridge.flushWebViewCookiesAsync()
            webView.stopLoading()
            webView.destroy()
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = extras.glassContainer,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(listOf(extras.accentPrimary.copy(alpha = 0.50f), extras.specularBottom))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { if (webView.canGoBack()) webView.goBack() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = { if (webView.canGoForward()) webView.goForward() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = { webView.reload() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = extras.accentPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pageTitle.ifBlank { lStr(R.string.search_browser_current) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = targetUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Direct 1-tap "Select This" / "In List ✓" toggle when a video/clip is opened or playing
                if (currentCandidateUrl != null) {
                    val pillAccent = if (isCurrentInList) extras.accentSecondary else extras.accentPrimary
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillAccent.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                        border = BorderStroke(1.2.dp, pillAccent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                currentOnToggleItem(
                                    currentCandidateUrl,
                                    activeMediaTitle ?: pageTitle.ifBlank { currentCandidateUrl },
                                    activeMediaThumb
                                )
                            }
                            .testTag("browser_select_active_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrentInList) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = null,
                                tint = pillAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = lStr(if (isCurrentInList) R.string.browser_selected_this else R.string.browser_select_this),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = pillAccent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun injectMediaSelectionScript(webView: WebView) {
    val script = """
        (function() {
            if (!window.__prismSelectedKeys) window.__prismSelectedKeys = [];
            if (!document.getElementById('prismflow-pick-style')) {
                var styleEl = document.createElement('style');
                styleEl.id = 'prismflow-pick-style';
                styleEl.textContent =
                    '[data-prism-host="1"]{position:relative!important;}' +
                    '.prism-pick-btn{position:absolute;top:8px;left:8px;z-index:9999;padding:4px 10px;' +
                    'border-radius:999px;font-size:11px;font-weight:700;cursor:pointer;' +
                    'background:rgba(8,16,30,0.90);color:#7EE8FA;border:1.5px solid rgba(56,228,255,0.82);' +
                    'transform:translateZ(0);will-change:transform;}' +
                    '.prism-pick-btn.picked{background:rgba(0,224,150,0.94);color:#021A12;border:1.5px solid #9FFFE0;}';
                (document.head || document.documentElement).appendChild(styleEl);
            }
            function canonicalKey(u) {
                if (!u) return '';
                var m = u.match(/[?&]v=([A-Za-z0-9_-]{6,})/);
                if (m && m[1]) return 'yt:' + m[1];
                var s = u.match(/(?:youtu\.be|youtube\.com\/shorts|youtube\.com\/live)\/([A-Za-z0-9_-]{6,})/);
                if (s && s[1]) return 'yt:' + s[1];
                return u.split('#')[0].replace(/\/+$/, '');
            }
            function applyBtnState(btn, isPicked) {
                if (isPicked) {
                    if (!btn.classList.contains('picked')) btn.classList.add('picked');
                    if (btn.textContent !== '✓ List') btn.textContent = '✓ List';
                } else {
                    if (btn.classList.contains('picked')) btn.classList.remove('picked');
                    if (btn.textContent !== '+ List') btn.textContent = '+ List';
                }
            }
            window.__prismSyncSelection = function(keys) {
                window.__prismSelectedKeys = Array.isArray(keys) ? keys : [];
                var keySet = {};
                for (var i = 0; i < window.__prismSelectedKeys.length; i++) {
                    keySet[window.__prismSelectedKeys[i]] = true;
                }
                var btns = document.getElementsByClassName('prism-pick-btn');
                for (var j = 0; j < btns.length; j++) {
                    var btn = btns[j];
                    var k = btn.getAttribute('data-prism-key') || '';
                    applyBtnState(btn, !!keySet[k]);
                }
            };
            function inferTitle(card, link) {
                var h = card.querySelector('h3, h4, .media-item-headline, #video-title, .compact-media-item-headline, .soundTitle__title');
                var raw = (h && (h.innerText || h.textContent)) || link.getAttribute('aria-label') || link.innerText || document.title || '';
                return raw.replace(/\s+/g, ' ').trim().slice(0, 140);
            }
            function inferThumb(card, url) {
                var img = card.querySelector('img[src], ytm-thumbnail-cover img');
                if (img && img.src && img.src.indexOf('http') === 0) return img.src;
                var m = url.match(/(?:[?&]v=|youtu\.be\/|\/shorts\/|\/live\/)([A-Za-z0-9_-]{11})/);
                if (m && m[1]) return 'https://i.ytimg.com/vi/' + m[1] + '/hqdefault.jpg';
                return '';
            }
            function attachButton(host, link) {
                if (!host || host.getAttribute('data-prism-host') === '1') return;
                var href = link.href || '';
                if (!href || href.indexOf('http') !== 0) return;
                host.setAttribute('data-prism-host', '1');
                var key = canonicalKey(href);
                var btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'prism-pick-btn';
                btn.setAttribute('data-prism-key', key);
                applyBtnState(btn, window.__prismSelectedKeys.indexOf(key) >= 0);
                btn.addEventListener('click', function(e) {
                    e.preventDefault();
                    e.stopPropagation();
                    if (e.stopImmediatePropagation) e.stopImmediatePropagation();
                    var title = inferTitle(host, link);
                    var thumb = inferThumb(host, href);
                    if (window.PrismFlowBridge) {
                        window.PrismFlowBridge.toggleResult(href, title, thumb);
                    }
                }, true);
                host.appendChild(btn);
            }
            var io = window.__prismIO || (typeof IntersectionObserver !== 'undefined' ? new IntersectionObserver(function(entries) {
                for (var i = 0; i < entries.length; i++) {
                    var entry = entries[i];
                    if (entry.isIntersecting) {
                        var host = entry.target;
                        io.unobserve(host);
                        var link = host.__prismLink;
                        if (link) attachButton(host, link);
                    }
                }
            }, { rootMargin: '320px 0px' }) : null);
            window.__prismIO = io;
            var CARD_SELECTOR =
                'ytm-video-with-context-renderer a[href*="/watch"]:not([data-prism-bound]), ' +
                'ytm-compact-video-renderer a[href*="/watch"]:not([data-prism-bound]), ' +
                'ytm-rich-item-renderer a[href*="/watch"]:not([data-prism-bound]), ' +
                'ytm-reel-item-renderer a[href*="/shorts/"]:not([data-prism-bound]), ' +
                'ytm-playlist-video-renderer a[href*="/watch"]:not([data-prism-bound]), ' +
                'li.searchList__item a.sound__coverArt:not([data-prism-bound]), ' +
                'div.sound__body a.soundTitle__title:not([data-prism-bound]), ' +
                'a[href*="/video/"]:not([data-prism-bound]), a[href*="/w/"]:not([data-prism-bound]), a[href*="/details/"]:not([data-prism-bound])';
            function scanCards() {
                var anchors = document.querySelectorAll(CARD_SELECTOR);
                for (var i = 0; i < anchors.length; i++) {
                    var link = anchors[i];
                    link.setAttribute('data-prism-bound', '1');
                    var href = link.href || '';
                    if (!href || href.indexOf('http') !== 0) continue;
                    var host = link.closest('ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-rich-item-renderer, ytm-reel-item-renderer, ytm-playlist-video-renderer, li.searchList__item, div.sound__body, article, .video-miniature') || link.parentElement;
                    if (!host || host.getAttribute('data-prism-host') === '1' || host.__prismQueued) continue;
                    if (io) {
                        host.__prismQueued = true;
                        host.__prismLink = link;
                        io.observe(host);
                    } else {
                        attachButton(host, link);
                    }
                }
            }
            var lastActiveUrl = '';
            function reportActiveMedia() {
                var u = window.location.href || '';
                var hasPlayer = !!document.querySelector('video, audio');
                var isWatch = /\/watch|\/shorts\/|\/live\/|\/video\/|\/w\/|\/details\//i.test(u) ||
                    (u.indexOf('soundcloud.com/') >= 0 && u.split('soundcloud.com/')[1].split('/').filter(Boolean).length >= 2);
                if (!isWatch && !hasPlayer) {
                    lastActiveUrl = '';
                    return;
                }
                if (u !== lastActiveUrl) {
                    lastActiveUrl = u;
                    var h = document.querySelector('h2.slim-video-information-title, h1, .watch-main-col h2, .soundTitle__title span');
                    var title = (h && (h.innerText || h.textContent)) || document.title || u;
                    var thumb = inferThumb(document.body, u);
                    if (window.PrismFlowBridge) {
                        window.PrismFlowBridge.onActiveMedia(u, title.replace(/\s+/g, ' ').trim(), thumb);
                    }
                }
            }
            if (!window.__prismObserverAttached) {
                window.__prismObserverAttached = true;
                var rafScheduled = false;
                var schedule = function() {
                    if (rafScheduled) return;
                    rafScheduled = true;
                    window.requestAnimationFrame(function() {
                        rafScheduled = false;
                        scanCards();
                        reportActiveMedia();
                    });
                };
                var rootTarget = document.body || document.documentElement;
                if (rootTarget) {
                    new MutationObserver(function(mutations) {
                        for (var m = 0; m < mutations.length; m++) {
                            if (mutations[m].addedNodes && mutations[m].addedNodes.length > 0) {
                                schedule();
                                break;
                            }
                        }
                    }).observe(rootTarget, { childList: true, subtree: true });
                }
                document.addEventListener('play', reportActiveMedia, true);
                window.addEventListener('popstate', schedule);
                window.addEventListener('hashchange', schedule);
            }
            scanCards();
            reportActiveMedia();
        })();
    """.trimIndent()
    webView.evaluateJavascript(script, null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchDownloadTwoTabSheet(
    config: CaptureConfigState,
    searchState: OnlineSearchUiState,
    isBrowserFrameMode: Boolean,
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onApplyPreset: (DownloadMode, ResolutionPref, VideoCodecPref, VideoContainer, AudioCodecPref, AudioContainer, AudioPostProcessMode) -> Unit,
    onModeChange: (DownloadMode) -> Unit,
    onVideoContainerChange: (VideoContainer) -> Unit,
    onAudioContainerChange: (AudioContainer) -> Unit,
    onVideoCodecChange: (VideoCodecPref) -> Unit,
    onAudioCodecChange: (AudioCodecPref) -> Unit,
    onResolutionChange: (ResolutionPref) -> Unit,
    onPostProcessModeChange: (AudioPostProcessMode) -> Unit,
    onVocalCutStrengthChange: (Float) -> Unit,
    onPreserveBassToggle: (Boolean) -> Unit,
    onStemBalanceChange: (Float) -> Unit,
    onMidiInstrumentChange: (MidiInstrumentPreset) -> Unit,
    onMidiSensitivityChange: (Float) -> Unit,
    onLiveStreamToggle: (Boolean) -> Unit,
    onAria2cToggle: (Boolean) -> Unit,
    onSavePresetsClick: () -> Unit,
    onToggleStagedItem: (String, String, String?) -> Boolean,
    onRemoveStagedItem: (String) -> Unit,
    onClearStagedItems: () -> Unit,
    onConfirmDownload: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val stagedItems = searchState.stagedItems
    val currentBrowserUrl = searchState.activeBrowserMediaUrl ?: searchState.browserCurrentUrl
    val currentBrowserTitle = searchState.activeBrowserMediaTitle ?: searchState.browserPageTitle
    val currentBrowserKey = canonicalBrowserUrlKey(currentBrowserUrl)
    val canAddCurrentBrowserPage = isBrowserFrameMode &&
        currentBrowserUrl.startsWith("http") &&
        stagedItems.none { canonicalBrowserUrlKey(it.url) == currentBrowserKey }

    val canDownload = stagedItems.isNotEmpty() || (isBrowserFrameMode && currentBrowserUrl.startsWith("http"))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.glassDock,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = lStr(R.string.search_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.45f else 0.72f),
                contentColor = extras.accentPrimary,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = extras.accentPrimary
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = lStr(R.string.sheet_tab_preset_config),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    },
                    modifier = Modifier.testTag("download_sheet_tab_config")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = lStr(R.string.sheet_tab_list_count, stagedItems.size),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    },
                    modifier = Modifier.testTag("download_sheet_tab_list")
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PresetStripRow(config = config, onApplyPreset = onApplyPreset)

                    DownloadAddonStrip(
                        config = config,
                        onSelectMode = onPostProcessModeChange,
                        onVocalCutStrengthChange = onVocalCutStrengthChange,
                        onPreserveBassToggle = onPreserveBassToggle,
                        onStemBalanceChange = onStemBalanceChange,
                        onMidiInstrumentChange = onMidiInstrumentChange,
                        onMidiSensitivityChange = onMidiSensitivityChange
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    CodecStudioContent(
                        config = config,
                        includeAddonStrip = false,
                        onModeChange = onModeChange,
                        onVideoContainerChange = onVideoContainerChange,
                        onAudioContainerChange = onAudioContainerChange,
                        onVideoCodecChange = onVideoCodecChange,
                        onAudioCodecChange = onAudioCodecChange,
                        onResolutionChange = onResolutionChange,
                        onPostProcessModeChange = onPostProcessModeChange,
                        onVocalCutStrengthChange = onVocalCutStrengthChange,
                        onPreserveBassToggle = onPreserveBassToggle,
                        onStemBalanceChange = onStemBalanceChange,
                        onMidiInstrumentChange = onMidiInstrumentChange,
                        onMidiSensitivityChange = onMidiSensitivityChange,
                        onLiveStreamToggle = onLiveStreamToggle,
                        onAria2cToggle = onAria2cToggle,
                        onSavePresetsClick = onSavePresetsClick
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 200.dp, max = 430.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lStr(R.string.search_selected_count, stagedItems.size),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = extras.accentSecondary
                        )
                        if (stagedItems.isNotEmpty()) {
                            TextButton(
                                onClick = onClearStagedItems,
                                modifier = Modifier.testTag("sheet_clear_list_button")
                            ) {
                                Text(
                                    text = lStr(R.string.sheet_clear_list),
                                    color = extras.statusError,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (canAddCurrentBrowserPage) {
                        FilledTonalButton(
                            onClick = {
                                onToggleStagedItem(
                                    currentBrowserUrl,
                                    currentBrowserTitle,
                                    searchState.activeBrowserMediaThumb
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = extras.accentPrimary.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                                contentColor = extras.accentPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${lStr(R.string.sheet_add_current_page)}: ${currentBrowserTitle.take(28)}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (stagedItems.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.48f else 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lStr(R.string.sheet_list_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(stagedItems, key = { it.url }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.65f else 0.88f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp, 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!item.thumbnailUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = item.thumbnailUrl,
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = extras.accentPrimary)
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PlatformBadge(platform = item.platform)
                                                Text(
                                                    text = item.url,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { onRemoveStagedItem(item.url) },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("remove_staged_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = lStr(R.string.sheet_remove_item),
                                                tint = extras.statusError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val downloadBtnText = if (stagedItems.size > 1) {
                "${lStr(R.string.action_add_queue)} (${stagedItems.size})"
            } else {
                lStr(R.string.action_add_queue)
            }
            LiquidGradientButton(
                text = downloadBtnText,
                icon = Icons.Rounded.Download,
                enabled = canDownload,
                onClick = onConfirmDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_search_download_button")
            )
        }
    }
}

@Composable
internal fun SearchResultCard(
    result: OnlineSearchResult,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onInspect: () -> Unit,
    onQuickDownload: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlightAccent = if (selected) extras.accentSecondary else extras.accentPrimary,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleSelect, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Select result",
                    tint = if (selected) extras.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .size(86.dp, 58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!result.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = result.thumbnailUrl,
                        contentDescription = result.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = extras.accentPrimary)
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformBadge(platform = result.platform)
                    Text(
                        text = buildString {
                            append(result.uploader)
                            if (result.durationSec > 0L) append(" • ${formatDuration(result.durationSec)}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onInspect) {
                Icon(Icons.Rounded.Radar, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.action_analyze), color = extras.accentPrimary)
            }
            TextButton(onClick = onQuickDownload) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.search_fab_download), color = extras.accentSecondary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
