package bg.anastasov.tsenomer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Everything lives in two small JSON files in the app's private storage. */
object Repo {
    private val lock = Any()
    private lateinit var dir: File
    private val _products = MutableStateFlow<List<Product>>(emptyList())
    private val _settings = MutableStateFlow(Settings())
    val products: StateFlow<List<Product>> = _products
    val settings: StateFlow<Settings> = _settings

    fun init(ctx: Context) = synchronized(lock) {
        if (::dir.isInitialized) return
        dir = ctx.applicationContext.filesDir
        _products.value = readProducts()
        _settings.value = readSettings()
    }

    /** Re-read from disk (the background check may have run in another process). */
    fun reload() = synchronized(lock) {
        _products.value = readProducts()
    }

    fun add(url: String, r: PriceFetcher.Result, target: Double?, name: String = r.name): Product = synchronized(lock) {
        val now = System.currentTimeMillis()
        val p = Product(
            id = UUID.randomUUID().toString(), url = url, name = name.trim().ifBlank { r.name }, store = PriceFetcher.storeOf(url),
            currency = r.currency, history = listOf(PricePoint(now, r.price)), target = target,
            addedAt = now, lastChecked = now
        )
        save(listOf(p) + readProducts())
        p
    }

    fun update(id: String, f: (Product) -> Product) = synchronized(lock) {
        save(readProducts().map { if (it.id == id) f(it) else it })
    }

    fun remove(id: String) = synchronized(lock) {
        save(readProducts().filterNot { it.id == id })
        File(File(dir, "thumbs"), "$id.jpg").delete()
    }

    fun thumbFile(id: String) = File(File(dir, "thumbs"), "$id.jpg")

    fun setSettings(f: (Settings) -> Settings) = synchronized(lock) {
        val s = f(_settings.value)
        _settings.value = s
        File(dir, "settings.json").writeText(JSONObject().apply {
            put("skin", s.skin); put("mode", s.mode); put("hours", s.hours)
            put("notifyDown", s.notifyDown); put("notifyUp", s.notifyUp); put("minPercent", s.minPercent)
            put("askedNotif", s.askedNotif)
        }.toString())
    }

    private fun save(list: List<Product>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        val tmp = File(dir, "products.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(File(dir, "products.json"))
        _products.value = list
    }

    private fun readProducts(): List<Product> = try {
        val f = File(dir, "products.json")
        if (!f.exists()) emptyList() else {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { runCatching { fromJson(arr.getJSONObject(it)) }.getOrNull() }
        }
    } catch (_: Exception) { emptyList() }

    private fun readSettings(): Settings = try {
        val o = JSONObject(File(dir, "settings.json").readText())
        Settings(
            skin = o.optString("skin", "c"), mode = o.optString("mode", "auto"), hours = o.optInt("hours", 3),
            notifyDown = o.optBoolean("notifyDown", true), notifyUp = o.optBoolean("notifyUp", true),
            minPercent = o.optInt("minPercent", 0), askedNotif = o.optBoolean("askedNotif", false)
        )
    } catch (_: Exception) { Settings() }

    private fun toJson(p: Product) = JSONObject().apply {
        put("id", p.id); put("url", p.url); put("name", p.name); put("store", p.store); put("currency", p.currency)
        put("history", JSONArray().apply { p.history.forEach { put(JSONArray().put(it.t).put(it.p)) } })
        p.target?.let { put("target", it) }
        put("addedAt", p.addedAt); put("lastChecked", p.lastChecked)
        p.error?.let { put("error", it) }
        put("thumb", p.thumb)
    }

    private fun fromJson(o: JSONObject): Product {
        val h = o.getJSONArray("history")
        val hist = (0 until h.length()).map { h.getJSONArray(it).let { a -> PricePoint(a.getLong(0), a.getDouble(1)) } }
        require(hist.isNotEmpty())
        return Product(
            id = o.getString("id"), url = o.getString("url"), name = o.getString("name"), store = o.optString("store"),
            currency = o.optString("currency", "EUR"), history = hist,
            target = if (o.has("target")) o.getDouble("target") else null,
            addedAt = o.optLong("addedAt"), lastChecked = o.optLong("lastChecked"),
            error = if (o.has("error")) o.getString("error") else null,
            thumb = o.optLong("thumb", 0)
        )
    }
}
