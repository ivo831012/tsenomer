package bg.anastasov.tsenomer.data

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.Charset

class FetchError(message: String) : Exception(message)

/**
 * Reads the product name and price from any shop page. Almost every shop puts them in
 * standard hidden fields for search engines (schema.org JSON-LD, microdata or Open Graph
 * meta tags), so no per-shop code is needed.
 */
object PriceFetcher {
    data class Result(val name: String, val price: Double, val currency: String)

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun storeOf(url: String): String = try {
        (URI(url.trim()).host ?: url).removePrefix("www.").removePrefix("m.")
    } catch (_: Exception) { url }

    private val urlRe = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /** Pulls the first link out of shared text like "Виж това! https://…". */
    fun extractUrl(text: String): String? = urlRe.find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?')

    init {
        // Some shops set a cookie on the first visit and redirect; keep cookies between requests.
        if (java.net.CookieHandler.getDefault() == null) java.net.CookieHandler.setDefault(java.net.CookieManager())
    }

    fun fetch(url: String): Result {
        val html = download(url)
        return parse(html) ?: throw FetchError("Не намерих цена на тази страница")
    }

    private fun download(start: String): String {
        var url = start
        repeat(6) {
            val c = (URL(url).openConnection() as HttpURLConnection)
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 15000
                c.readTimeout = 20000
                c.setRequestProperty("User-Agent", UA)
                c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                c.setRequestProperty("Accept-Language", "bg-BG,bg;q=0.9,en;q=0.8")
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: throw FetchError("Сайтът пренасочи без адрес")
                    url = URL(URL(url), loc).toString()
                    return@repeat
                }
                if (code == 403 || code == 429 || code == 503) throw FetchError("Сайтът не пуска автоматични проверки ($code)")
                if (code == 404 || code == 410) throw FetchError("Страницата вече не съществува")
                if (code >= 400) throw FetchError("Сайтът върна грешка $code")
                val cs = c.contentType?.let { Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
                val bytes = c.inputStream.use { s ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(16384)
                    while (true) {
                        val n = s.read(buf); if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > 4_000_000) break
                    }
                    out.toByteArray()
                }
                val charset = runCatching { Charset.forName(cs ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
                return String(bytes, charset)
            } catch (e: FetchError) {
                throw e
            } catch (e: UnknownHostException) {
                throw FetchError("Няма връзка с интернет")
            } catch (e: IOException) {
                throw FetchError("Няма връзка със сайта")
            } finally {
                c.disconnect()
            }
        }
        throw FetchError("Твърде много пренасочвания")
    }

    // ---------- parsing ----------

    fun parse(html: String): Result? {
        val ld = fromJsonLd(html)
        val metas = metaTags(html)
        fun meta(vararg keys: String): String? = keys.firstNotNullOfOrNull { k -> metas[k]?.takeIf { it.isNotBlank() } }

        val name = (ld?.first ?: meta("og:title", "twitter:title") ?: titleTag(html))?.let { clean(it) }
        var price = ld?.second
        var currency = ld?.third

        if (price == null) {
            price = meta("product:price:amount", "og:price:amount", "price", "product:sale_price:amount")?.let { number(it) }
                ?: itempropPrice(html)
            currency = currency ?: meta("product:price:currency", "og:price:currency", "pricecurrency")
        }
        if (currency == null) currency = meta("product:price:currency", "og:price:currency", "pricecurrency")
            ?: itempropContent(html, "priceCurrency")
        if (price == null || price <= 0 || name.isNullOrBlank()) return null
        return Result(name, price, (currency ?: "EUR").uppercase().trim())
    }

    private val ldRe = Regex(
        """<script[^>]*type\s*=\s*["']?application/ld\+json["']?[^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    /** name, price, currency from the first schema.org Product that carries a price. */
    private fun fromJsonLd(html: String): Triple<String?, Double?, String?>? {
        var fallbackName: String? = null
        for (m in ldRe.findAll(html)) {
            val raw = m.groupValues[1].trim().removePrefix("<!--").removeSuffix("-->").trim()
            val root = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: continue
            val found = mutableListOf<JSONObject>()
            collectProducts(root, found, 0)
            for (p in found) {
                val name = p.optString("name").takeIf { it.isNotBlank() }
                if (fallbackName == null) fallbackName = name
                val (price, cur) = offerPrice(p.opt("offers")) ?: continue
                return Triple(name ?: fallbackName, price, cur)
            }
        }
        return if (fallbackName != null) Triple(fallbackName, null, null) else null
    }

    private fun isProduct(o: JSONObject): Boolean {
        val t = o.opt("@type") ?: return false
        val types = if (t is JSONArray) (0 until t.length()).map { t.optString(it) } else listOf(t.toString())
        return types.any { it.endsWith("Product", ignoreCase = true) || it.equals("ProductGroup", true) || it.equals("IndividualProduct", true) }
    }

    private fun collectProducts(v: Any?, out: MutableList<JSONObject>, depth: Int) {
        if (depth > 8) return
        when (v) {
            is JSONObject -> {
                if (isProduct(v)) out.add(v)
                v.keys().forEach { k -> collectProducts(v.opt(k), out, depth + 1) }
            }
            is JSONArray -> for (i in 0 until v.length()) collectProducts(v.opt(i), out, depth + 1)
        }
    }

    private fun offerPrice(offers: Any?): Pair<Double, String?>? {
        when (offers) {
            is JSONArray -> {
                val all = (0 until offers.length()).mapNotNull { offerPrice(offers.opt(it)) }
                return all.minByOrNull { it.first }
            }
            is JSONObject -> {
                val cur = offers.optString("priceCurrency").takeIf { it.isNotBlank() }
                for (k in listOf("price", "lowPrice")) {
                    val v = offers.opt(k)
                    val n = when (v) {
                        is Number -> v.toDouble()
                        is String -> number(v)
                        else -> null
                    }
                    if (n != null && n > 0) return n to cur
                }
                offers.opt("priceSpecification")?.let { spec ->
                    offerPrice(spec)?.let { return it.first to (it.second ?: cur) }
                }
                offers.opt("offers")?.let { return offerPrice(it) }
            }
        }
        return null
    }

    private val metaRe = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val attrRe = Regex("""([\w:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""")

    private fun attrs(tag: String): Map<String, String> =
        attrRe.findAll(tag).associate { m ->
            m.groupValues[1].lowercase() to (m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } })
        }

    private fun metaTags(html: String): Map<String, String> {
        val out = HashMap<String, String>()
        for (m in metaRe.findAll(html)) {
            val a = attrs(m.value)
            val key = (a["property"] ?: a["name"] ?: a["itemprop"])?.lowercase() ?: continue
            val content = a["content"] ?: continue
            out.putIfAbsent(key, content)
        }
        return out
    }

    private val itempropRe = Regex("""<[a-z]+\b[^>]*\bitemprop\s*=\s*["']?(price|priceCurrency)["']?[^>]*>([^<]*)""", RegexOption.IGNORE_CASE)

    private fun itempropContent(html: String, prop: String): String? {
        for (m in itempropRe.findAll(html)) {
            if (!m.groupValues[1].equals(prop, true)) continue
            val a = attrs(m.value.substringBefore('>'))
            val v = a["content"]?.takeIf { it.isNotBlank() } ?: m.groupValues[2].trim().takeIf { it.isNotBlank() }
            if (v != null) return v
        }
        return null
    }

    private fun itempropPrice(html: String): Double? = itempropContent(html, "price")?.let { number(it) }

    private fun titleTag(html: String): String? =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)

    private fun clean(s: String): String = decode(s).replace(Regex("\\s+"), " ").trim()

    private fun decode(s: String): String {
        var r = s
        r = Regex("&#(\\d+);").replace(r) { runCatching { String(Character.toChars(it.groupValues[1].toInt())) }.getOrDefault("") }
        r = Regex("&#x([0-9a-fA-F]+);").replace(r) { runCatching { String(Character.toChars(it.groupValues[1].toInt(16))) }.getOrDefault("") }
        return r.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&nbsp;", " ").replace("&amp;", "&")
    }

    /** "1 299,90 лв." / "1.299,90" / "1,299.90" / "279.00" / "279,00" → number. */
    fun number(raw: String): Double? {
        val s = raw.replace(" ", "").replace(" ", "").replace(" ", "")
            .replace(Regex("[^0-9.,]"), "")
            .trim('.', ',')   // "лв." leaves a stray dot at the end
        if (s.isEmpty() || s.none { it.isDigit() }) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val norm = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            }
            lastComma >= 0 -> {
                val decimals = s.length - lastComma - 1
                if (s.count { it == ',' } == 1 && decimals != 3) s.replace(',', '.') else s.replace(",", "")
            }
            lastDot >= 0 -> {
                val decimals = s.length - lastDot - 1
                if (s.count { it == '.' } == 1 && decimals != 3) s else s.replace(".", "")
            }
            else -> s
        }
        return norm.trim('.').toDoubleOrNull()
    }
}
