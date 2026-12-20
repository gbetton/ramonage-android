package com.gbetton.ramonage.feature.route

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The pictures of the map, kept in memory once loaded.
 *
 * @param decoding where the pictures are decoded, away from the main thread.
 * @param onLoaded called each time one more can be drawn.
 */
class MapTiles(
    private val repository: DayRouteRepository,
    private val scope: CoroutineScope,
    private val decoding: CoroutineDispatcher,
    private val onLoaded: () -> Unit,
) {
    private val pictures = LruCache<Tile, Bitmap>(MAX_PICTURES)
    private val loading = mutableMapOf<Tile, Job>()

    /** The picture of [tile]; null while it loads, which this starts. */
    fun picture(tile: Tile): Bitmap? = pictures[tile] ?: null.also { if (tile !in loading) load(tile) }

    /** Stops loading all but [shown], which would otherwise wait behind those the map has left. */
    fun keepOnly(shown: Collection<Tile>) {
        val left = loading.keys - shown.toSet()
        left.forEach { loading.remove(it)?.cancel() }
    }

    /**
     * Loads [tile], again after a while when the network or the server fails, as long as it is shown: the network of a
     * car comes and goes. A tile refused stays in [loading], so not asked again before the map leaves it.
     */
    private fun load(tile: Tile) {
        // Started once kept in [loading], which it leaves once loaded.
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                var answer = repository.tile(tile)
                while (answer is ApiResult.Failure && answer.error.mayPass()) {
                    delay(RETRY_MS)
                    answer = repository.tile(tile)
                }
                val bytes = (answer as? ApiResult.Success)?.value ?: return@launch
                val picture =
                    withContext(decoding) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } ?: return@launch
                loading.remove(tile)
                pictures.put(tile, picture)
                onLoaded()
            }
        loading[tile] = job
        job.start()
    }

    private fun ApiError.mayPass() = this is ApiError.Network || (this is ApiError.Http && code >= SERVER_ERRORS)

    private companion object {
        /** Three large screens, about 30 MB. */
        const val MAX_PICTURES = 120
        const val RETRY_MS = 15_000L
        const val SERVER_ERRORS = 500
    }
}
