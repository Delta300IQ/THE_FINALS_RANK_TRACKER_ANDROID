package com.example.finalsranktracker

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────────────────────
// Actus : une page d'article, sans cartes. On vient ici pour lire.
// ─────────────────────────────────────────────────────────────
private fun newsDate(date: Long, isEnglish: Boolean): String =
    if (date <= 0) "" else SimpleDateFormat(if (isEnglish) "MMM d, yyyy" else "d MMM yyyy", if (isEnglish) Locale.US else Locale.FRANCE).format(Date(date))

// Chargeur d'images partagé : anime les GIF et garde images et GIF sur le téléphone (voir NewsMedia)
@Composable
private fun rememberNewsImageLoader(): ImageLoader {
    val ctx = LocalContext.current
    return remember { NewsMedia.imageLoader(ctx) }
}

/** natural : proportions d'origine (images et GIF des articles) ; sinon recadrée en 16:9 (vignettes). */
@Composable
private fun NewsImage(url: String?, modifier: Modifier = Modifier.fillMaxWidth(), natural: Boolean = false) {
    if (url == null) return
    val ctx = LocalContext.current
    AsyncImage(
        model = url,
        imageLoader = rememberNewsImageLoader(),
        contentDescription = null,
        contentScale = if (natural) ContentScale.FillWidth else ContentScale.Crop,
        onSuccess = { NewsMedia.record(ctx, url) },
        modifier = modifier
            .then(if (natural) Modifier.heightIn(min = 120.dp) else Modifier.aspectRatio(16f / 9f))
            .clip(Ui.radius)
            .background(Tone.raised)
    )
}

// Vidéo muette en boucle (les "GIF" du site). Le lecteur n'existe que lorsque la vidéo est à l'écran :
// hors écran il est libéré (aucun décodage pendant le défilement), et la miniature prend sa place.
@Composable
private fun NewsLoopVideo(streamUrl: String, ratio: Float) {
    val ctx = LocalContext.current
    val view = LocalView.current
    var visible by remember(streamUrl) { mutableStateOf(false) }
    var started by remember(streamUrl) { mutableStateOf(false) }
    val thumb = streamUrl.substringBeforeLast("/playlist.m3u8") + "/thumbnail"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio.coerceIn(0.5f, 4f))
            .clip(Ui.radius)
            .background(Tone.raised)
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

/** Étiquette d'une rubrique de patch note (NEW CONTENT, BALANCE…). */
@Composable
private fun NewsTag(tag: String) {
    val strong = tag.contains("STORE") || tag.contains("DLC")
    Text(
        tag, style = Ui.label, color = if (strong) Tone.ink else Tone.text, maxLines = 1,
        modifier = Modifier.background(if (strong) Tone.gold else Tone.raised, Ui.radius).padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

/** Plein écran : l'article choisi (résumé et images), puis la liste des précédents. Tirer vers le bas actualise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewsScreen(initial: NewsPage, s: Strings, onRefreshed: (NewsPage) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var articles by remember { mutableStateOf(initial.articles) }
    var nextOffset by remember { mutableStateOf(initial.nextOffset) }
    var selected by remember { mutableStateOf(initial.articles.firstOrNull()?.url) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Notice?>(null) }
    DisposableEffect(Unit) { onDispose { NewsMedia.releasePlayers() } }

    // Recharge la première page et garde l'article affiché s'il y est encore
    val refresh: () -> Unit = {
        refreshing = true
        scope.launch {
            val fresh = withContext(Dispatchers.IO) { pullNews(ctx) }
            if (fresh != null && fresh.articles.isNotEmpty()) {
                articles = fresh.articles
                nextOffset = fresh.nextOffset
                loadFailed = false
                if (fresh.articles.none { it.url == selected }) selected = fresh.articles.first().url
                onRefreshed(fresh)
                notice = Notice(s.newsUpToDate)
            } else notice = Notice(s.newsRefreshFailed, Tone.warn)
            refreshing = false
        }
    }

    Box(Modifier.screen()) {
        GameBackdrop()
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Ui.xs), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.AutoMirrored.Filled.ArrowBack, s.back, onClick = onClose)
                Text(s.newsTitle.uppercase(), style = Ui.title, color = Tone.text, modifier = Modifier.semantics { heading() })
            }
            val pull = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = refreshing, onRefresh = refresh, state = pull, modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(state = pull, isRefreshing = refreshing, containerColor = Tone.raised, color = Tone.gold, modifier = Modifier.align(Alignment.TopCenter))
                }
            ) {
                // Chaque article est une page : le suivant, plus ancien, arrive par la droite
                val indexOf = { url: String? -> articles.indexOfFirst { it.url == url } }
                AnimatedContent(selected, transitionSpec = { slidePages(forward = indexOf(targetState) > indexOf(initialState)) }, label = "article") { url ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).readable().padding(horizontal = Ui.screenH).padding(bottom = Ui.xl)) {
                        Panel {
                            val article = articles.getOrNull(indexOf(url))
                            if (article == null) Text(s.newsError, style = Ui.read, color = Tone.text) else Article(article, s)
                        }
                        Spacer(Modifier.height(Ui.gap))
                        Column(Modifier.fillMaxWidth().panel().padding(horizontal = Ui.lg).padding(top = Ui.md)) { PreviousNews(articles, url, s) { selected = it } }
                        Spacer(Modifier.height(Ui.gap))
                        if (loadingMore) Box(Modifier.fillMaxWidth().padding(Ui.md), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        } else if (nextOffset != null) {
                            if (loadFailed) Panel(Modifier.padding(bottom = Ui.gap), padding = Ui.md) { Text(s.newsError, style = Ui.label, color = Tone.warn) }
                            SecondaryButton(s.newsLoadMore, Modifier.fillMaxWidth()) {
                                loadingMore = true
                                loadFailed = false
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
        NoticeHost(notice, { notice = null }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
private fun Article(article: NewsArticle, s: Strings) {
    val uriHandler = LocalUriHandler.current
    // Image d'en-tête seulement si l'introduction n'a pas déjà la sienne (sinon doublon)
    val introHasImage = article.sections.firstOrNull()?.let { it.tag.isEmpty() && it.image != null } == true
    if (!introHasImage && article.thumb != null) {
        NewsImage(article.thumb)
        Spacer(Modifier.height(Ui.lg))
    }
    Text(newsDate(article.date, s.isEnglish), style = Ui.label, color = Tone.soft)
    Text(article.title, style = Ui.title, color = Tone.text, modifier = Modifier.semantics { heading() })
    if (article.sections.isEmpty()) {
        Spacer(Modifier.height(Ui.sm))
        Text(s.newsNoSummary, style = Ui.read, color = Tone.text)
    }
    article.sections.forEachIndexed { i, section ->
        val titled = section.tag.isNotEmpty() || section.title.isNotEmpty()
        Spacer(Modifier.height(if (i == 0 && !titled) Ui.md else Ui.xl))
        if (section.tag.isNotEmpty()) {
            NewsTag(section.tag)
            Spacer(Modifier.height(Ui.xs))
        }
        if (section.title.isNotEmpty()) Text(section.title, style = Ui.heading, color = Tone.text, modifier = Modifier.semantics { heading() })
        if (section.blurb != null) {
            Spacer(Modifier.height(Ui.xs))
            Text(section.blurb, style = Ui.read, color = Tone.text)
        }
        section.images.forEach { media ->
            Spacer(Modifier.height(Ui.md))
            val video = newsVideoParts(media)
            if (video != null) NewsLoopVideo(video.first, video.second) else NewsImage(media, natural = true)
        }
    }
    Spacer(Modifier.height(Ui.xl))
    SecondaryButton(
        s.patchReadFull + if (s.patchEnglishOnly.isNotEmpty()) " (" + s.patchEnglishOnly + ")" else "", Modifier.fillMaxWidth(), color = Tone.gold
    ) { uriHandler.openUri(article.url) }
}

@Composable
private fun PreviousNews(articles: List<NewsArticle>, selected: String?, s: Strings, onSelect: (String) -> Unit) {
    SectionTitle(s.newsPrevious)
    Spacer(Modifier.height(Ui.xs))
    articles.filter { it.url != selected }.forEachIndexed { i, a ->
        if (i > 0) Rule()
        NewsRow(a, s, Modifier.clickable(role = Role.Button) { onSelect(a.url) })
    }
}

/** Vignette et titre sur une ligne, même présentation sur l'accueil et dans la liste. */
@Composable
private fun NewsRow(article: NewsArticle, s: Strings, modifier: Modifier = Modifier, extra: @Composable ColumnScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(vertical = Ui.md), verticalAlignment = Alignment.CenterVertically) {
        if (article.thumb != null) {
            NewsImage(article.thumb, Modifier.width(112.dp))
            Spacer(Modifier.width(Ui.md))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Moins de 3 jours
                if (article.date > 0 && System.currentTimeMillis() - article.date < 3L * 86_400_000) {
                    Text(s.newsNew, style = Ui.label, color = Tone.gold)
                    Spacer(Modifier.width(Ui.sm))
                }
                Text(newsDate(article.date, s.isEnglish), style = Ui.caption, color = Tone.soft)
            }
            Text(article.title, style = Ui.body, color = Tone.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            extra()
        }
    }
}

/** Dernier article sur l'accueil : discret, une seule ligne de contenu en plus du titre. */
@Composable
internal fun NewsPreview(article: NewsArticle, s: Strings) {
    NewsRow(article, s) {
        val teaser = article.highlights.take(3).joinToString(" · ") { it.title }.ifBlank { article.sections.firstNotNullOfOrNull { it.blurb } ?: s.patchNoHighlights }
        Text(teaser, style = Ui.caption, color = Tone.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
