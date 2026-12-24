package io.kinescope.sdk.player

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@UnstableApi
internal class KinescopeManifestPrefetchDataSourceFactory(
    private val upstream: DataSource.Factory,
    private val manifestUri: Uri,
) : DataSource.Factory {

    private class Prefetched(val bytes: ByteArray, val uri: Uri)

    private val consumed = AtomicBoolean(false)
    private val prefetch: Future<Prefetched?> = EXECUTOR.submit(Callable { runCatching { download() }.getOrNull() })

    private fun download(): Prefetched {
        val source = upstream.createDataSource()
        try {
            source.open(DataSpec(manifestUri))
            val bytes = DataSourceUtil.readToEnd(source)
            return Prefetched(bytes, source.uri ?: manifestUri)
        } finally {
            source.close()
        }
    }

    override fun createDataSource(): DataSource = PrefetchingDataSource()

    private inner class PrefetchingDataSource : DataSource {
        private val listeners = mutableListOf<TransferListener>()
        private var current: DataSource? = null
        private var currentUri: Uri? = null

        override fun addTransferListener(transferListener: TransferListener) {
            listeners += transferListener
        }

        override fun open(dataSpec: DataSpec): Long {
            val prefetched = if (dataSpec.uri == manifestUri && dataSpec.position == 0L &&
                consumed.compareAndSet(false, true)
            ) {
                runCatching { prefetch.get(PREFETCH_WAIT_MS, TimeUnit.MILLISECONDS) }.getOrNull()
            } else {
                null
            }
            val source: DataSource = if (prefetched != null) {
                ByteArrayDataSource(prefetched.bytes)
            } else {
                upstream.createDataSource()
            }
            listeners.forEach { source.addTransferListener(it) }
            current = source
            val length = source.open(dataSpec)
            currentUri = prefetched?.uri ?: source.uri
            return length
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            checkNotNull(current).read(buffer, offset, length)

        override fun getUri(): Uri? = currentUri

        override fun getResponseHeaders(): Map<String, List<String>> =
            current?.responseHeaders ?: emptyMap()

        override fun close() {
            try {
                current?.close()
            } finally {
                current = null
                currentUri = null
            }
        }
    }

    private companion object {
        const val PREFETCH_WAIT_MS = 10_000L

        val EXECUTOR = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "KinescopeManifestPrefetch").apply { isDaemon = true }
        }
    }
}
