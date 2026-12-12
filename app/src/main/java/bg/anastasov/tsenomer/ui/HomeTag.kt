package bg.anastasov.tsenomer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.Product
import bg.anastasov.tsenomer.data.Trend
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Variant B — "Етикет". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTag(products: List<Product>, ui: UiState, a: Actions) {
    val s = LocalSkin.current
    val shown = sortForList(products.filter { ui.filter == null || it.trend == ui.filter })
    val now = System.currentTimeMillis()

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = ui.refreshing, onRefresh = { a.refreshAll() }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "head") {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            val d = SimpleDateFormat("EEEE, d MMMM", Locale("bg")).format(Date(now)).replaceFirstChar { it.uppercase() }
                            Label(d, s.muted, 13)
                            Text("Ценомер", style = TextStyle(fontFamily = Unbounded, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-1).sp, color = s.text))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoundButton(Ico.SLIDERS, "Настройки", { a.settings() })
                            RoundButton(Ico.REFRESH, "Провери сега", { a.refreshAll() }, spinning = ui.refreshing, filled = true)
                        }
                    }
                }
                item(key = "summary") { Summary(products, now) }
                if (products.isNotEmpty()) item(key = "chips") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Всички · ${products.size}", ui.filter == null) { ui.filter = null }
                        Chip("↓ Поевтинели", ui.filter == Trend.DOWN) { ui.filter = if (ui.filter == Trend.DOWN) null else Trend.DOWN }
                        Chip("↑ Поскъпнали", ui.filter == Trend.UP) { ui.filter = if (ui.filter == Trend.UP) null else Trend.UP }
                    }
                }
                items(shown, key = { it.id }) { p ->
                    TagCard(p, ui.checkingId == p.id, Modifier.animateItem()) { a.open(p.id) }
                }
                if (products.isNotEmpty() && shown.isEmpty()) item(key = "none") {
                    Label(if (ui.filter == Trend.DOWN) "Засега нищо не е поевтиняло." else "Засега нищо не е поскъпнало.", s.muted, 14,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp))
                }
                if (products.size == 1) item(key = "hint") { ShareHint() }
            }
        }
        ActionButton(
            "Постави линк", Ico.PLUS, { a.add() },
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 18.dp, end = 22.dp, bottom = 22.dp)
        )
    }
}

@Composable
private fun Summary(products: List<Product>, now: Long) {
    val s = LocalSkin.current
    val day = 24L * 3600 * 1000
    val today = products.filter { it.trend == Trend.DOWN && it.lastChangeAt > now - day }
    val saved = products.filter { it.trend == Trend.DOWN }.sumOf { -it.change }
    val cur = products.firstOrNull()?.currency ?: "EUR"
    val (title, sub) = when {
        products.isEmpty() -> "Още не следиш нищо" to "Постави линк към продукт отдолу"
        today.isNotEmpty() -> (if (today.size == 1) "1 продукт поевтиня днес" else "${today.size} продукта поевтиняха днес") to
            "Общо спестяваш ${Fmt.money(saved, cur)}"
        saved > 0 -> "Няма нови намаления днес" to "Общо спестяваш ${Fmt.money(saved, cur)}"
        else -> "Няма промени засега" to "Следиш ${Fmt.products(products.size)} · проверено ${Fmt.ago(products.maxOf { it.lastChecked })}"
    }
    val ink = if (s.dark) s.surface else s.ink
    val onInk = if (s.dark) s.text else s.onInk
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ink)
            .then(if (s.dark) Modifier.border(2.dp, s.ink, RoundedCornerShape(20.dp)) else Modifier)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(s.accent), contentAlignment = Alignment.Center) {
            Icon(Ico.TAG, androidx.compose.ui.graphics.Color(0xFF1B1B1B), 22.dp, stroke = 2.4f)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = onInk))
            Label(sub, if (s.dark) s.muted else s.inkMuted, 13)
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val s = LocalSkin.current
    val bg by animateColorAsState(if (selected) s.ink else s.bg, label = "chip")
    val fg by animateColorAsState(if (selected) s.onInk else s.text, label = "chipT")
    Box(
        Modifier.tap(onClick = onClick).clip(RoundedCornerShape(999.dp)).background(bg)
            .border(1.5.dp, s.ink, RoundedCornerShape(999.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = fg))
    }
}

val TagShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp)

@Composable
private fun TagCard(p: Product, checking: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalSkin.current
    Box(modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp).tap(scaleTo = 0.97f, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().card(s, TagShape).padding(start = 34.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Thumb(p, 42.dp, RoundedCornerShape(8.dp), bordered = true)
            Column(Modifier.weight(1f)) {
                Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = s.text))
                Spacer(Modifier.height(2.dp))
                Text(if (p.error != null) "${p.store} · не успях да проверя" else p.store, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = s.body, fontSize = 12.sp, color = if (p.error != null) s.upText else s.muted))
            }
            Column(horizontalAlignment = Alignment.End) {
                if (p.trend != Trend.SAME && p.previous != null)
                    Text(Fmt.price(p.previous!!, p.currency), style = TextStyle(fontFamily = s.body, fontSize = 12.sp, color = s.muted, textDecoration = TextDecoration.LineThrough))
                Text(Fmt.price(p.price, p.currency), style = TextStyle(fontFamily = Unbounded, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = s.text))
            }
            Box(Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(s.trendBg(p.trend)).padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                if (checking) Spinner(s.trendText(p.trend), 14.dp)
                else Text(Fmt.signedPct(p), textAlign = TextAlign.Center, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = s.trendText(p.trend)))
            }
        }
        // the hole of the price tag
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(12.dp).clip(CircleShape)
                .background(s.bg).border(2.dp, s.ink, CircleShape)
        )
    }
}
