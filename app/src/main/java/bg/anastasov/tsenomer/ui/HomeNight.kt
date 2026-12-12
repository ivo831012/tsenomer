package bg.anastasov.tsenomer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.Product
import bg.anastasov.tsenomer.data.Trend
import kotlin.random.Random

/** Variant D — "Нощен полет" (Drift colours: midnight navy, moon white, safety orange). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeNight(products: List<Product>, ui: UiState, a: Actions) {
    val s = LocalSkin.current
    val shown = sortForList(products.filter { ui.filter == null || it.trend == ui.filter })
    val now = System.currentTimeMillis()
    val day = 24L * 3600 * 1000
    val saved = products.filter { it.trend == Trend.DOWN }.sumOf { -it.change }
    val today = products.count { it.trend == Trend.DOWN && it.lastChangeAt > now - day }
    val cur = products.firstOrNull()?.currency ?: "EUR"

    Box(Modifier.fillMaxSize()) {
        if (s.dark) Stars()
        PullToRefreshBox(isRefreshing = ui.refreshing, onRefresh = { a.refreshAll() }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "head") {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("• ЦЕНОМЕР", style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 3.sp, color = s.text))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundButton(Ico.REFRESH, "Провери сега", { a.refreshAll() }, spinning = ui.refreshing)
                            RoundButton(Ico.SLIDERS, "Настройки", { a.settings() })
                        }
                    }
                }
                item(key = "big") {
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (products.isEmpty()) "ДОБРЕ ДОШЪЛ НА БОРДА" else "СПЕСТЕНИ ДО МОМЕНТА",
                            style = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.sp, color = s.muted)
                        )
                        val big = if (saved < 0.005) "0" else "−" + Fmt.money(saved, cur).substringBeforeLast(' ')
                        AnimatedContent(
                            targetState = big,
                            transitionSpec = { (slideInVertically(spring(0.7f, 380f)) { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut()) },
                            label = "big"
                        ) { t ->
                            Text(
                                buildAnnotatedString {
                                    append("$t ")
                                    withStyle(SpanStyle(color = s.accent)) { append(Fmt.symbol(cur)) }
                                },
                                style = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Bold, fontSize = 92.sp, lineHeight = 92.sp, letterSpacing = (-2).sp, color = s.text)
                            )
                        }
                        Label(
                            when {
                                products.isEmpty() -> "Постави линк към продукт и ще следя цената вместо теб."
                                today > 0 -> "${if (today == 1) "1 продукт поевтиня" else "$today продукта поевтиняха"} днес. Следиш ${products.size}."
                                else -> "Няма нови намаления днес. Следиш ${products.size}."
                            },
                            s.muted, 15
                        )
                    }
                }
                if (products.isNotEmpty()) item(key = "chips") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NightChip("Всички", ui.filter == null) { ui.filter = null }
                        NightChip("↓ Поевтинели", ui.filter == Trend.DOWN) { ui.filter = if (ui.filter == Trend.DOWN) null else Trend.DOWN }
                        NightChip("↑ Поскъпнали", ui.filter == Trend.UP) { ui.filter = if (ui.filter == Trend.UP) null else Trend.UP }
                    }
                }
                items(shown, key = { it.id }) { p -> NightCard(p, ui.checkingId == p.id, Modifier.animateItem()) { a.open(p.id) } }
                if (products.isNotEmpty() && shown.isEmpty()) item(key = "none") {
                    Label(if (ui.filter == Trend.DOWN) "Засега нищо не е поевтиняло." else "Засега нищо не е поскъпнало.", s.muted, 14,
                        modifier = Modifier.padding(vertical = 24.dp))
                }
                if (products.size == 1) item(key = "hint") { ShareHint() }
            }
        }
        ActionButton(
            "Следи нов продукт", Ico.PLUS, { a.add() },
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 22.dp), fill = true
        )
    }
}

/** A quiet field of stars behind the dark night look. */
@Composable
private fun Stars() {
    val s = LocalSkin.current
    val stars = remember { val r = Random(7); List(70) { Triple(r.nextFloat(), r.nextFloat(), 0.15f + r.nextFloat() * 0.45f) } }
    Canvas(Modifier.fillMaxSize()) {
        stars.forEach { (x, y, a) ->
            drawCircle(s.text.copy(alpha = a), radius = if (a > 0.5f) 1.6.dp.toPx() else 1.dp.toPx(), center = Offset(x * size.width, y * size.height))
        }
    }
}

@Composable
private fun NightChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val s = LocalSkin.current
    val bg by animateColorAsState(if (selected) s.ink else androidx.compose.ui.graphics.Color.Transparent, label = "nchip")
    val fg by animateColorAsState(if (selected) s.onInk else s.text, label = "nchipT")
    Box(
        Modifier.tap(onClick = onClick).clip(RoundedCornerShape(999.dp)).background(bg)
            .border(1.dp, if (selected) s.ink else s.ink.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, style = TextStyle(fontFamily = Manrope, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 13.sp, color = fg))
    }
}

@Composable
private fun NightCard(p: Product, checking: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalSkin.current
    Row(
        modifier.fillMaxWidth().tap(scaleTo = 0.97f, onClick = onClick).card(s, RoundedCornerShape(18.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            Thumb(p, 48.dp, RoundedCornerShape(12.dp))
            if (checking) Box(Modifier.align(Alignment.Center)) { Spinner(s.accent, 18.dp) }
        }
        Column(Modifier.weight(1f)) {
            Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = s.text))
            Spacer(Modifier.height(3.dp))
            Text(if (p.error != null) "${p.store} · грешка" else p.store, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Mono, fontSize = 11.sp, color = if (p.error != null) s.downText else s.muted))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Fmt.price(p.price, p.currency), style = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Medium, fontSize = 18.sp, color = s.text))
            Text(Fmt.delta(p), style = TextStyle(fontFamily = Mono, fontSize = 11.sp, color = s.trendText(p.trend)))
        }
    }
}
