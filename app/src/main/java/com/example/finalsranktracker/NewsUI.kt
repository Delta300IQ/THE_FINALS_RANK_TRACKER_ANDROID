package com.example.finalsranktracker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import com.example.finalsranktracker.ui.IconTile
import com.example.finalsranktracker.ui.SecondaryButton
import com.example.finalsranktracker.ui.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun newsDate(date: Long, isEnglish: Boolean): String =
    if (date <= 0) "" else java.text.SimpleDateFormat(
        if (isEnglish) "MMM d, yyyy" else "d MMM yyyy",
        if (isEnglish) java.util.Locale.US else java.util.Locale.FRANCE
    ).format(java.util.Date(date)).uppercase()

// Chargeur d'images partagé : anime les GIF et garde images/GIF sur le téléphone (voir NewsMedia)
@Composable
private fun rememberNewsImageLoader(): ImageLoader {
    val ctx = LocalContext.current
    return remember { NewsMedia.imageLoader(ctx) }
}

// natural = true : garde les proportions d'origine (images et GIF des articles) ; sinon recadré en 16:9 (vignettes)
@Composable
private fun NewsImage(url: String?, modifier: Modifier = Modifier, natural: Boolean = false) {
    if (url == null) return
    val ctx = LocalContext.current
    AsyncImage(
        model = url,
        imageLoader = rememberNewsImageLoader(),
        contentDescription = null,
        contentScale = if (natural) ContentScale.FillWidth else ContentScale.Crop,
        onSuccess = { NewsMedia.record(ctx, url) },
        modifier = modifier
            .fillMaxWidth()
            .then(if (natural) Modifier.heightIn(min = 120.dp) else Modifier.aspectRatio(16f / 9f))
            .clip(Ui.radius)
            .background(Ui.inkRaised)
    )
}

// Vidéo muette en boucle (les "GIF" du site). Le lecteur n'existe que lorsque la vidéo est à l'écran :
// hors écran il est libéré (aucun décodage pendant le défilement), et la miniature prend sa place.
@Composable
private fun NewsLoopVideo(streamUrl: String, ratio: Float) {
    val ctx = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    var visible by remember(streamUrl) { mutableStateOf(false) }
    var started by remember(streamUrl) { mutableStateOf(false) }
    val thumb = streamUrl.substringBeforeLast("/playlist.m3u8") + "/thumbnail"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio.coerceIn(0.5f, 4f))
            .clip(Ui.radius)
            .background(Ui.inkRaised)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInWindow()
                // visible si au moins un quart de la vidéo est dans la fenêtre
                val shown = (minOf(b.bottom, view.height.toFloat()) - maxOf(b.top, 0f)).coerceAtLeast(0f)
                visible = coords.size.height > 0 && shown >= coords.size.height / 4f
            }
    ) {
        // Pendant un défilement rapide, les vidéos ne font que passer : on ne lance la lecture
        // qu'après 0,3 s de visibilité continue
        var active by remember(streamUrl) { mutableStateOf(false) }
        LaunchedEffect(visible) {
            if (visible) { kotlinx.coroutines.delay(300); active = true } else active = false
        }
        if (active) {
            val player = remember(streamUrl) { NewsMedia.acquirePlayer(ctx, streamUrl) }
            DisposableEffect(player) {
                val listener = object : androidx.media3.common.Player.Listener {
                    override fun onRenderedFirstFrame() { started = true }
                }
                player.addListener(listener)
                onDispose {
                    player.removeListener(listener)
                    NewsMedia.recyclePlayer(player)
                    started = false
                }
            }
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { c -> android.view.TextureView(c).also { player.setVideoTextureView(it) } }
            )
        }
        if (!started) {
            AsyncImage(
                model = thumb,
                imageLoader = rememberNewsImageLoader(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { NewsMedia.record(ctx, thumb) },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun TagChip(tag: String, palette: Palette, highlight: Boolean = false) {
    val isStore = highlight || tag.contains("STORE") || tag.contains("DLC")
    Box(
        modifier = Modifier
            .background(if (isStore) palette.accent else Ui.ink, Ui.radius)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(tag, style = Ui.label.copy(fontSize = 12.sp, letterSpacing = 0.8.sp), color = if (isStore) Color.Black else Color.White, maxLines = 1)
    }
}

// Écran plein écran : article sélectionné (résumé + images), puis liste des anciens articles
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
internal fun NewsScreen(
    initial: NewsPage, startIndex: Int, palette: Palette, isEnglish: Boolean,
    onRefreshed: (NewsPage) -> Unit = {}, onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val st = stringsFor(isEnglish)
        val uriHandler = LocalUriHandler.current
        val scope = rememberCoroutineScope()
        var articles by remember { mutableStateOf(initial.articles) }
        var nextOffset by remember { mutableStateOf(initial.nextOffset) }
        var loadingMore by remember { mutableStateOf(false) }
        var loadFailed by remember { mutableStateOf(false) }
        var selected by remember { mutableIntStateOf(startIndex.coerceIn(0, (initial.articles.size - 1).coerceAtLeast(0))) }
        val scroll = rememberScrollState()
        LaunchedEffect(selected) { scroll.animateScrollTo(0) }
        DisposableEffect(Unit) { onDispose { NewsMedia.releasePlayers() } }
        val ctx = LocalContext.current
        var refreshing by remember { mutableStateOf(false) }
        var refreshMsg by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(refreshMsg) { if (refreshMsg != null) { kotlinx.coroutines.delay(2500); refreshMsg = null } }
        // Tirer vers le bas : recharge la 1re page, garde l'article affiché s'il y est encore
        val onPull: () -> Unit = {
            refreshing = true
            scope.launch {
                val fresh = withContext(Dispatchers.IO) { pullNews(ctx) }
                if (fresh != null && fresh.articles.isNotEmpty()) {
                    val currentUrl = articles.getOrNull(selected)?.url
                    articles = fresh.articles
                    nextOffset = fresh.nextOffset
                    loadFailed = false
                    selected = fresh.articles.indexOfFirst { it.url == currentUrl }.takeIf { it >= 0 } ?: 0
                    onRefreshed(fresh)
                    refreshMsg = st.newsUpToDate
                } else refreshMsg = st.newsRefreshFailed
                refreshing = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(Color(0xFF9FB6CD), Color(0xFF606979)), radius = 1200f))
        ) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                // En-tête
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Ui.sm, vertical = Ui.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconTile(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = st.back, bordered = false, onClick = onClose)
                    Spacer(Modifier.width(Ui.xs))
                    Text(st.newsTitle, style = Ui.title, color = palette.accent)
                }
                val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = onPull,
                    state = pullState,
                    modifier = Modifier.fillMaxSize(),
                    // Indicateur aux couleurs de l'app : arc doré sur fond sombre
                    indicator = {
                        androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                            state = pullState, isRefreshing = refreshing,
                            containerColor = Ui.ink, color = palette.accent,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                ) {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = Ui.screenH)
                        .padding(bottom = Ui.xl)
                ) {
                    val article = articles.getOrNull(selected)
                    if (article == null) {
                        Text(st.newsError, style = Ui.body, color = palette.textPrimary)
                    } else {
                        // ── Article sélectionné ──
                        // Image d'en-tête seulement si l'intro de l'article n'a pas déjà la sienne (sinon doublon)
                        val introHasImage = article.sections.firstOrNull()?.let { it.tag.isEmpty() && it.image != null } == true
                        if (!introHasImage && article.thumb != null) {
                            NewsImage(article.thumb)
                            Spacer(Modifier.height(Ui.md))
                        }
                        Text(newsDate(article.date, isEnglish), style = Ui.label, color = palette.textMuted)
                        Text(article.title.uppercase(), style = Ui.title.copy(fontSize = 26.sp), color = Color.White)

                        if (article.sections.isEmpty()) {
                            Spacer(Modifier.height(Ui.sm))
                            Text(st.newsNoSummary, style = Ui.body.copy(fontWeight = FontWeight.Normal), color = palette.textPrimary)
                        }
                        article.sections.forEach { sec ->
                            Spacer(Modifier.height(Ui.lg))
                            Column(modifier = Modifier.fillMaxWidth().background(palette.surface, Ui.radius).padding(Ui.md)) {
                                if (sec.tag.isNotEmpty() || sec.title.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (sec.tag.isNotEmpty()) { TagChip(sec.tag, palette); Spacer(Modifier.width(Ui.sm)) }
                                        if (sec.title.isNotEmpty()) Text(sec.title, style = Ui.headline.copy(fontSize = 18.sp, fontStyle = FontStyle.Italic), color = palette.textPrimary)
                                    }
                                }
                                sec.images.forEach { media ->
                                    Spacer(Modifier.height(Ui.sm))
                                    val video = newsVideoParts(media)
                                    if (video != null) NewsLoopVideo(video.first, video.second)
                                    else NewsImage(media, natural = true)
                                }
                                if (sec.blurb != null) {
                                    Spacer(Modifier.height(Ui.sm))
                                    Text(sec.blurb, style = Ui.body.copy(fontWeight = FontWeight.Normal, fontSize = 15.sp), color = palette.textPrimary)
                                }
                            }
                        }

                        Spacer(Modifier.height(Ui.lg))
                        SecondaryButton(
                            text = st.patchReadFull + if (!isEnglish) " (" + st.patchEnglishOnly.lowercase() + ")" else "",
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            textColor = palette.accent
                        ) { uriHandler.openUri(article.url) }
                    }

                    // ── Anciens articles ──
                    Spacer(Modifier.height(Ui.xl))
                    SectionLabel(st.newsPrevious, palette, forceWhite = true, largeText = true)
                    Spacer(Modifier.height(Ui.sm))
                    articles.forEachIndexed { i, a ->
                        val isCurrent = i == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .background(if (isCurrent) Color.White else Ui.ink, Ui.radius)
                                .clickable(enabled = !isCurrent) { selected = i }
                                .padding(Ui.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (a.thumb != null) {
                                AsyncImage(
                                    model = a.thumb, imageLoader = rememberNewsImageLoader(), contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(96.dp).aspectRatio(16f / 9f).clip(Ui.radius).background(Ui.inkRaised)
                                )
                                Spacer(Modifier.width(Ui.md))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    a.title.uppercase(), style = Ui.body.copy(fontStyle = FontStyle.Italic),
                                    color = if (isCurrent) Color.Black else Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(newsDate(a.date, isEnglish), style = Ui.caption, color = if (isCurrent) Color.DarkGray else Ui.idle)
                            }
                        }
                    }

                    Spacer(Modifier.height(Ui.sm))
                    when {
                        loadingMore -> Box(Modifier.fillMaxWidth().padding(Ui.md), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        }
                        nextOffset != null -> {
                            if (loadFailed) Text(st.newsError, style = Ui.caption, color = palette.textPrimary, modifier = Modifier.padding(bottom = Ui.sm))
                            SecondaryButton(text = st.newsLoadMore, modifier = Modifier.fillMaxWidth()) {
                                loadingMore = true; loadFailed = false
                                scope.launch {
                                    val page = withContext(Dispatchers.IO) { fetchNewsPage(nextOffset) }
                                    if (page != null) { articles = articles + page.articles; nextOffset = page.nextOffset } else loadFailed = true
                                    loadingMore = false
                                }
                            }
                        }
                    }
                }
                }
            }
            // Résultat de l'actualisation, en surimpression (ne décale pas le contenu)
            refreshMsg?.let { msg ->
                Text(
                    msg, style = Ui.caption.copy(fontWeight = FontWeight.Bold), color = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = Ui.lg)
                        .background(Ui.ink, Ui.radius).border(1.dp, Ui.line, Ui.radius)
                        .padding(horizontal = Ui.md, vertical = Ui.sm)
                )
            }
        }
    }
}

// Aperçu sur l'accueil : dernier post (mise à jour ou autre), image + jusqu'à 4 nouveautés ou le début du texte
@Composable
internal fun NewsPreviewCard(article: NewsArticle, palette: Palette, isEnglish: Boolean, onOpen: () -> Unit) {
    val st = stringsFor(isEnglish)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface, Ui.radius)
            .border(1.dp, Ui.line, Ui.radius)
            .clickable(onClickLabel = st.newsTitle) { onOpen() }
            .padding(Ui.lg)
    ) {
        NewsImage(article.thumb)
        if (article.thumb != null) Spacer(Modifier.height(Ui.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Post de moins de 3 jours : pastille NEW
            if (article.date > 0 && System.currentTimeMillis() - article.date < 3L * 24 * 60 * 60 * 1000) {
                TagChip(st.newsNew, palette, highlight = true)
                Spacer(Modifier.width(Ui.sm))
            }
            Text((if (article.isUpdate) st.patchCardTitle else st.newsCardLatest) + " · " + newsDate(article.date, isEnglish), style = Ui.label, color = palette.textMuted)
        }
        Spacer(Modifier.height(2.dp))
        Text(article.title.uppercase(), style = Ui.headline.copy(fontStyle = FontStyle.Italic), color = palette.textPrimary)
        val hl = article.highlights.take(4)
        if (hl.isEmpty()) {
            // Post sans rubriques (lettre, annonce…) : on montre le début du texte
            val intro = article.sections.firstNotNullOfOrNull { it.blurb }
            Spacer(Modifier.height(Ui.xs))
            Text(
                intro ?: st.patchNoHighlights, style = Ui.body.copy(fontWeight = FontWeight.Normal),
                color = if (intro != null) palette.textPrimary else palette.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
        }
        hl.forEach { h ->
            Spacer(Modifier.height(Ui.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TagChip(h.tag, palette)
                Spacer(Modifier.width(Ui.sm))
                Text(h.title, style = Ui.body, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(Ui.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(st.newsSeeAll, style = Ui.caption.copy(fontWeight = FontWeight.Bold), color = palette.accent, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.accent)
        }
    }
}
