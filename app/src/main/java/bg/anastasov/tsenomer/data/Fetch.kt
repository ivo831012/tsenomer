package bg.anastasov.tsenomer.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.math.max

/**
 * Tries, in order: a plain request (fast) → Shopify's JSON for the product → a hidden
 * real browser (WebView), which gets past most "no robots" protections and pages that
 * draw their price with JavaScript.
 */
object Fetch {
    suspend fun product(ctx: Context, url: String): PriceFetcher.Result {
        val shopifyFirst = PriceFetcher.isShopify(url) && url.contains("variant=")
        var first: FetchError? = null

        if (shopifyFirst) runCatching { return withContext(Dispatchers.IO) { PriceFetcher.fetchShopify(url) } }

        try {
            return withContext(Dispatchers.IO) { PriceFetcher.fetch(url) }
        } catch (e: FetchError) {
            first = e
            if (e.kind == FailKind.GONE) throw e
        } catch (e: Exception) {
            first = FetchError("Няма връзка със сайта", FailKind.NET)
        }

        if (!shopifyFirst && PriceFetcher.isShopify(url)) {
            runCatching { return withContext(Dispatchers.IO) { PriceFetcher.fetchShopify(url) } }
        }

        if (first?.kind != FailKind.NET) {
            val r = runCatching { WebFetcher.load(ctx, url) }.getOrNull()
            if (r != null) return r
        }
        throw first ?: FetchError("Не намерих цена на тази страница")
    }

    fun thumbFile(ctx: Context, id: String) = File(File(ctx.filesDir, "thumbs").apply { mkdirs() }, "$id.jpg")

    /** Downloads the product picture and keeps only a small copy (about 200 px, a few KB). */
    suspend fun saveThumb(ctx: Context, id: String, imageUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(imageUrl).openConnection() as HttpURLConnection
            c.connectTimeout = 12000; c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            c.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*;q=0.8")
            val bytes = try {
                if (c.responseCode >= 400) return@runCatching false
                c.inputStream.use { it.readBytes() }
            } finally { c.disconnect() }
            if (bytes.size > 15_000_000) return@runCatching false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0) return@runCatching false
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 240) sample *= 2
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return@runCatching false
            val scale = 200f / max(raw.width, raw.height)
            val small = if (scale < 1f) Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true) else raw
            // flatten transparency onto white so PNG cut-outs look right as JPEG
            val out = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.RGB_565)
            android.graphics.Canvas(out).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(small, 0f, 0f, null) }
            thumbFile(ctx, id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 78, it) }
            true
        }.getOrDefault(false)
    }
}

object WebFetcher {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun load(ctx: Context, url: String, timeoutMs: Long = 25_000): PriceFetcher.Result? = withContext(Dispatchers.Main) {
        val wv = WebView(ctx.applicationContext)
        try {
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                blockNetworkImage = true
                loadsImagesAutomatically = false
                userAgentString = userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
            wv.webViewClient = WebViewClient()
            wv.loadUrl(url)
            withTimeoutOrNull(timeoutMs) {
                delay(2000)
                while (true) {
                    val html = html(wv)
                    if (html != null) {
                        val r = withContext(Dispatchers.Default) { PriceFetcher.parse(html) }
                        if (r != null) return@withTimeoutOrNull r.copy(image = r.image?.let { PriceFetcher.absolute(wv.url ?: url, it) })
                    }
                    delay(1500)
                }
                @Suppress("UNREACHABLE_CODE") null
            }
        } finally {
            wv.stopLoading()
            wv.destroy()
        }
    }

    private suspend fun html(wv: WebView): String? = suspendCancellableCoroutine { c ->
        wv.evaluateJavascript("document.documentElement.outerHTML") { r ->
            if (c.isActive) c.resume(runCatching { JSONArray("[$r]").getString(0) }.getOrNull())
        }
    }
}

/** Short background jobs that should finish even if the screen that started them closes. */
object Bg {
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
}
