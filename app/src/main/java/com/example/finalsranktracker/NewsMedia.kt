package com.example.finalsranktracker

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsDataSourceFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import java.io.File

// ─────────────────────────────────────────────────────────────
// Médias des actus : images/GIF (Coil) et vidéos en boucle (Media3), gardés sur le téléphone.
// Seuls les médias des articles de la 1re page (les 9 plus récents) sont conservés :
// le reste est supprimé à chaque mise à jour de la liste (pruneNewsMedia).
// ─────────────────────────────────────────────────────────────
private const val KEY_MEDIA_INDEX = "news_media_index"
private const val IMAGE_CACHE_MB = 150L
private const val VIDEO_CACHE_MB = 200L
private const val VIDEO_HOST = "https://video.squarespace-cdn.com"

internal object NewsMedia {
    @Volatile private var loader: ImageLoader? = null
    @Volatile private var videoCache: SimpleCache? = null
    private val recorded = mutableSetOf<String>()

    fun imageLoader(context: Context): ImageLoader = loader ?: synchronized(this) {
        loader ?: run {
            val app = context.applicationContext
            ImageLoader.Builder(app)
                .components {
                    if (android.os.Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
                }
                .diskCache {
                    DiskCache.Builder().directory(File(app.filesDir, "news_images")).maxSizeBytes(IMAGE_CACHE_MB * 1024 * 1024).build()
                }
                .respectCacheHeaders(false) // on garde les images même si le site demande de ne pas les mettre en cache
                .crossfade(true)
                .build()
                .also { loader = it }
        }
    }

    @OptIn(UnstableApi::class)
    private fun videoCache(context: Context): SimpleCache = videoCache ?: synchronized(this) {
        videoCache ?: SimpleCache(
            File(context.applicationContext.filesDir, "news_videos"),
            LeastRecentlyUsedCacheEvictor(VIDEO_CACHE_MB * 1024 * 1024),
            StandaloneDatabaseProvider(context.applicationContext)
        ).also { videoCache = it }
    }

    // Note chaque image affichée, pour pouvoir la supprimer plus tard
    fun record(context: Context, url: String) {
        synchronized(recorded) {
            if (recorded.isEmpty()) recorded += prefs(context).getStringSet(KEY_MEDIA_INDEX, emptySet()) ?: emptySet()
            if (recorded.add(url)) prefs(context).edit().putStringSet(KEY_MEDIA_INDEX, HashSet(recorded)).apply()
        }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Lecteur muet en boucle, qui lit d'abord dans le cache (listes de lecture, clés et segments).
    // Les liens signés du site expirent : on les range dans le cache sans leur signature.
    @OptIn(UnstableApi::class)
    fun createLoopPlayer(context: Context, streamUrl: String): ExoPlayer {
        val ctx = context.applicationContext
        val trackSelector = DefaultTrackSelector(ctx).apply {
            setParameters(
                buildUponParameters()
                    .setForceLowestBitrate(true)               // version 360p : légère et fluide
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true) // vidéos muettes : on ne télécharge pas le son
            )
        }
        val upstream = DefaultHttpDataSource.Factory().setUserAgent("Mozilla/5.0 (Android) FinalsRankTracker")
        val cached = CacheDataSource.Factory()
            .setCache(videoCache(ctx))
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory { spec -> spec.key ?: spec.uri.buildUpon().clearQuery().build().toString() }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val dataSources = HlsDataSourceFactory { cached.createDataSource() }
        return ExoPlayer.Builder(ctx).setTrackSelector(trackSelector).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ALL
            setMediaSource(HlsMediaSource.Factory(dataSources).createMediaSource(MediaItem.fromUri(streamUrl)))
            playWhenReady = true
            prepare()
        }
    }

    // Supprime les images et vidéos qui n'appartiennent pas aux articles de la 1re page
    @OptIn(UnstableApi::class)
    fun prune(context: Context, page: NewsPage) {
        val keepImages = mutableSetOf<String>()
        val keepVideos = mutableSetOf<String>()
        page.articles.forEach { a ->
            a.thumb?.let { keepImages += it }
            a.sections.flatMap { it.images }.forEach { media ->
                val video = newsVideoParts(media)
                if (video != null) {
                    val base = video.first.substringBeforeLast("/playlist.m3u8")
                    keepVideos += base
                    keepImages += "$base/thumbnail"
                } else keepImages += media
            }
        }
        // Images
        synchronized(recorded) {
            if (recorded.isEmpty()) recorded += prefs(context).getStringSet(KEY_MEDIA_INDEX, emptySet()) ?: emptySet()
            val stale = recorded.filter { it !in keepImages }
            if (stale.isNotEmpty()) {
                val disk = imageLoader(context).diskCache
                stale.forEach { url -> try { disk?.remove(url) } catch (e: Exception) {} }
                recorded -= stale.toSet()
                prefs(context).edit().putStringSet(KEY_MEDIA_INDEX, HashSet(recorded)).apply()
            }
        }
        // Vidéos (les clés de cache sont les URL des segments, sans signature)
        try {
            val cache = videoCache(context)
            cache.keys.filter { key -> key.startsWith(VIDEO_HOST) && keepVideos.none { key.startsWith(it) } }
                .forEach { cache.removeResource(it) }
        } catch (e: Exception) {}
    }
}
