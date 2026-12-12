package bg.anastasov.tsenomer.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import bg.anastasov.tsenomer.R
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.Product
import bg.anastasov.tsenomer.data.Repo
import bg.anastasov.tsenomer.data.Trend
import java.io.File

object Share {
    fun text(p: Product) = "${p.name}\n${Fmt.price(p.price, p.currency)} в ${p.store}" +
        (if (p.trend != Trend.SAME) " (${Fmt.delta(p)})" else "") + "\n${p.url}"

    fun link(ctx: Context, p: Product) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text(p))
        ctx.startActivity(Intent.createChooser(i, "Сподели линка").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun image(ctx: Context, p: Product, skin: Skin) {
        val bmp = render(ctx, p, skin)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "cenomer-${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text(p))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Сподели графиката").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private class Font(val tf: Typeface, val weight: Int)

    private fun font(ctx: Context, id: Int, weight: Int) =
        Font(runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: Typeface.DEFAULT, weight)

    /** A 1080×1350 card with the product, its price and the price history chart. */
    fun render(ctx: Context, p: Product, skin: Skin): Bitmap {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val tag = skin.isTag
        val display = when (skin.id) { "b" -> font(ctx, R.font.unbounded, 800); "d" -> font(ctx, R.font.oswald, 700); else -> font(ctx, R.font.prata, 400) }
        val bodyId = when (skin.id) { "b" -> R.font.onest; "d" -> R.font.manrope; else -> R.font.golos }
        val body = font(ctx, bodyId, 500)
        val bold = font(ctx, bodyId, 700)
        val bg = skin.bg.toArgb(); val text = skin.text.toArgb(); val muted = skin.muted.toArgb()
        val ink = skin.ink.toArgb()
        c.drawColor(bg)
        val pad = 80f

        fun paint(f: Font, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = f.tf; textSize = size; this.color = color
            runCatching { setFontVariationSettings("'wght' ${f.weight}") }
        }

        // header: logo
        c.drawText("Ценомер", pad, 140f, paint(display, 56f, if (tag) text else ink))
        val store = paint(body, 34f, muted)
        c.drawText(p.store, w - pad - store.measureText(p.store), 132f, store)

        // thumbnail + name
        var y = 210f
        val thumb = Repo.thumbFile(p.id).takeIf { p.thumb != 0L && it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        var textLeft = pad
        if (thumb != null) {
            val r = RectF(pad, y, pad + 200f, y + 200f)
            val pp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            if (tag) c.drawRoundRect(RectF(r.left + 8, r.top + 8, r.right + 8, r.bottom + 8), 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink })
            c.drawRoundRect(r, 24f, 24f, pp)
            val sc = minOf(176f / thumb.width, 176f / thumb.height)
            val tw = thumb.width * sc; val th = thumb.height * sc
            c.drawBitmap(thumb, null, RectF(r.centerX() - tw / 2, r.centerY() - th / 2, r.centerX() + tw / 2, r.centerY() + th / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            if (tag) c.drawRoundRect(r, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = ink })
            textLeft = pad + 240f
        }
        val nameP = paint(if (tag) font(ctx, R.font.unbounded, 700) else display, if (tag) 44f else 54f, text)
        val nameW = (w - pad - textLeft).toInt()
        val nameL = StaticLayout.Builder.obtain(p.name, 0, p.name.length, nameP, nameW)
            .setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, 1.1f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        c.save(); c.translate(textLeft, y + if (thumb != null) maxOf(0f, (200f - nameL.height) / 2) else 0f); nameL.draw(c); c.restore()
        y += maxOf(if (thumb != null) 200f else 0f, nameL.height.toFloat()) + 70f

        // price + change
        val priceP = paint(display, if (tag) 120f else 150f, if (tag || skin.dark) text else ink)
        val price = Fmt.price(p.price, p.currency)
        y += priceP.textSize * 0.8f
        c.drawText(price, pad, y, priceP)
        val delta = Fmt.delta(p)
        val dP = paint(bold, 36f, skin.trendText(p.trend).toArgb())
        val dw = dP.measureText(delta) + 52f
        val dTop = y + 34f
        c.drawRoundRect(RectF(pad, dTop, pad + dw, dTop + 70f), if (tag) 18f else 35f, if (tag) 18f else 35f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = skin.trendBg(p.trend).toArgb() })
        c.drawText(delta, pad + 26f, dTop + 48f, dP)
        y = dTop + 120f

        // chart card
        val card = RectF(pad, y, w - pad, y + 420f)
        val cardColor = skin.hero.toArgb()
        if (tag) c.drawRoundRect(RectF(card.left + 10, card.top + 10, card.right + 10, card.bottom + 10), 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink })
        c.drawRoundRect(card, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor })
        if (tag) c.drawRoundRect(card, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = ink })
        val faint = skin.heroMuted.toArgb()
        c.drawText("ИСТОРИЯ НА ЦЕНАТА", card.left + 44f, card.top + 70f, paint(bold, 28f, faint))
        val since = "от ${Fmt.date(p.addedAt)}"
        val sP = paint(body, 28f, faint)
        c.drawText(since, card.right - 44f - sP.measureText(since), card.top + 70f, sP)
        drawChart(c, p, RectF(card.left, card.top + 110f, card.right, card.bottom - 30f),
            line = if (tag) text else skin.heroLine.toArgb(),
            fill = if (tag) skin.accent.toArgb() else skin.heroLine.toArgb())
        y = card.bottom + 70f

        // stats
        val labels = listOf("Най-ниска" to Fmt.price(p.minPrice, p.currency), "Най-висока" to Fmt.price(p.maxPrice, p.currency), "Промени" to "${p.history.size - 1}")
        val colW = (w - pad * 2) / 3
        labels.forEachIndexed { i, (l, v) ->
            val x = pad + colW * i
            c.drawText(l, x, y, paint(body, 30f, muted))
            c.drawText(v, x, y + 50f, paint(bold, 38f, text))
        }

        // footer
        val foot = paint(body, 28f, muted)
        c.drawText("Следено с Ценомер", pad, h - 70f, foot)
        return bmp
    }

    private fun drawChart(c: Canvas, p: Product, r: RectF, line: Int, fill: Int) {
        val now = System.currentTimeMillis()
        val from = minOf(p.history.first().t - 6 * 3600_000L, now - 12 * 3600_000L)
        val span = (now - from).toDouble()
        val pts = ArrayList<Pair<Long, Double>>()
        pts.add(from to p.history.first().p)
        var last = p.history.first().p
        val slant = (span * 0.025).toLong()
        for (pt in p.history.drop(1)) {
            pts.add((pt.t - slant).coerceAtLeast(pts.last().first) to last)
            pts.add(pt.t to pt.p); last = pt.p
        }
        pts.add(now to last)
        val lo = pts.minOf { it.second }; val hi = pts.maxOf { it.second }
        val padY = r.height() * 0.15f
        fun x(t: Long) = r.left + ((t - from) / span * r.width()).toFloat()
        fun y(v: Double) = if (hi - lo < 1e-9) r.top + r.height() * 0.45f else r.top + padY + ((1 - (v - lo) / (hi - lo)) * (r.height() - padY * 2)).toFloat()
        val path = Path()
        pts.forEachIndexed { i, (t, v) -> if (i == 0) path.moveTo(x(t), y(v)) else path.lineTo(x(t), y(v)) }
        val area = Path(path).apply { lineTo(r.right, r.bottom); lineTo(r.left, r.bottom); close() }
        c.save(); c.clipRect(r)
        c.drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, r.top, 0f, r.bottom, (fill and 0x00FFFFFF) or (0x70 shl 24), fill and 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 7f; color = line; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        })
        c.restore()
        c.drawCircle(x(now) - 14f, y(last), 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = line })
    }
}
