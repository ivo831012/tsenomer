package bg.anastasov.tsenomer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.Product

private const val DAY = 24L * 3600 * 1000

/** Best deal: the biggest drop from the highest price seen. Falls back to the newest product. */
fun heroOf(list: List<Product>): Product? =
    list.filter { it.dropFromMax > 0.004 }.maxByOrNull { it.dropFromMax / it.maxPrice }
        ?: list.maxByOrNull { it.addedAt }

fun sortForList(list: List<Product>) = list.sortedByDescending { maxOf(it.lastChangeAt, it.addedAt) }

/** Variant C — "Спокоен". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCalm(products: List<Product>, ui: UiState, a: Actions) {
    val s = LocalSkin.current
    val hero = heroOf(products)
    val rest = sortForList(products.filter { it.id != hero?.id })

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = ui.refreshing, onRefresh = { a.refreshAll() }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "head") {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ценомер", style = TextStyle(fontFamily = Prata, fontSize = 28.sp, color = if (s.dark) s.downText else s.ink))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundButton(Ico.REFRESH, "Провери сега", { a.refreshAll() }, spinning = ui.refreshing)
                            RoundButton(Ico.BELL, "Известия и настройки", { a.settings() })
                        }
                    }
                }
                item(key = "hero") { HeroCard(hero, a) }
                if (rest.isNotEmpty()) {
                    item(key = "title") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Следени продукти", style = TextStyle(fontFamily = Prata, fontSize = 20.sp, color = s.text))
                            Label("${products.size} общо", s.muted, 13)
                        }
                    }
                    item(key = "list") {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(s.surface).padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            rest.forEachIndexed { i, p ->
                                CalmRow(p, last = i == rest.lastIndex, checking = ui.checkingId == p.id) { a.open(p.id) }
                            }
                        }
                    }
                } else if (hero != null) {
                    item(key = "hint") { ShareHint() }
                }
            }
        }
        ActionButton(
            "Следи нов продукт", Ico.PLUS, { a.add() },
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp)
        )
    }
}

@Composable
private fun HeroCard(p: Product?, a: Actions) {
    val s = LocalSkin.current
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(s.ink)
            .then(if (p != null) Modifier.tap(scaleTo = 0.98f) { a.open(p.id) } else Modifier)
            .padding(top = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val pad = Modifier.padding(horizontal = 20.dp)
        if (p == null) {
            Label("ЗАПОЧНИ ОТТУК", s.inkMuted, 12, modifier = pad)
            Text("Още не следиш нищо", modifier = pad, style = TextStyle(fontFamily = Prata, fontSize = 30.sp, lineHeight = 36.sp, color = s.onInk))
            Label(
                "Натисни „Следи нов продукт“ и постави линк — или в браузъра натисни „Сподели“ → Ценомер. " +
                    "Ще проверявам цената и ще ти кажа, щом поевтинее или поскъпне.",
                s.inkMuted, 14, modifier = pad.padding(bottom = 6.dp)
            )
            return@Column
        }
        val dropped = p.dropFromMax > 0.004
        Label(if (dropped) "НАЙ-ДОБРА ОФЕРТА ДНЕС" else "СЛЕДЯ ЦЕНАТА", s.inkMuted, 12, modifier = pad)
        Row(pad, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(p.name, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = s.onInk))
            if (p.thumb != 0L) Thumb(p, 52.dp, RoundedCornerShape(16.dp))
        }
        Row(pad, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimatedContent(
                targetState = Fmt.priceShort(p.price, p.currency),
                transitionSpec = { (slideInVertically(spring(0.7f, 400f)) { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut()) },
                label = "heroPrice"
            ) { t -> Text(t, style = TextStyle(fontFamily = Prata, fontSize = 40.sp, lineHeight = 44.sp, color = s.onInk)) }
            val badge = when {
                dropped && p.isLowest -> "↓ ${Fmt.money(p.dropFromMax, p.currency)} · най-ниска"
                dropped -> "↓ ${Fmt.money(p.dropFromMax, p.currency)} от най-високата"
                else -> "без промяна"
            }
            Pill(badge, s.inkMuted, Color0A3533)
        }
        val now = System.currentTimeMillis()
        val from = maxOf(now - 30 * DAY, p.history.first().t - DAY / 4).coerceAtMost(now - DAY / 2)
        PriceChart(
            p.history, from, now, line = s.heroLine, fill = s.heroLine.copy(alpha = 0.22f),
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 4.dp)
        )
        Row(pad.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(if (p.history.first().t < now - 30 * DAY) "преди 30 дни" else "от ${Fmt.date(p.addedAt)}", s.inkMuted, 11)
            Label(p.store, s.inkMuted, 11)
            Label("днес", s.inkMuted, 11)
        }
    }
}

private val Color0A3533 = androidx.compose.ui.graphics.Color(0xFF0A3533)

@Composable
private fun CalmRow(p: Product, last: Boolean, checking: Boolean, onClick: () -> Unit) {
    val s = LocalSkin.current
    Column(Modifier.fillMaxWidth().tap(scaleTo = 0.98f, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                Thumb(p, 44.dp, RoundedCornerShape(12.dp))
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp).size(14.dp).clip(CircleShape)
                        .background(s.surface).padding(2.dp).clip(CircleShape).background(s.trendDot(p.trend)),
                    contentAlignment = Alignment.Center
                ) { if (checking) Spinner(s.surface, 8.dp) }
            }
            Column(Modifier.weight(1f)) {
                Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = s.text))
                Spacer(Modifier.height(2.dp))
                val note = when {
                    p.error != null -> "не успях да проверя"
                    p.target != null -> "цел: ${Fmt.priceShort(p.target, p.currency)}"
                    p.history.size >= 2 -> Fmt.ago(p.lastChangeAt)
                    else -> "добавен ${Fmt.ago(p.addedAt)}"
                }
                Text("${p.store} · $note", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = s.body, fontSize = 12.sp, color = if (p.error != null) s.upText else s.muted))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.price(p.price, p.currency), style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = s.text))
                Text(Fmt.delta(p), style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = s.trendText(p.trend)))
            }
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(s.soft))
    }
}

@Composable
fun ShareHint() {
    val s = LocalSkin.current
    Row(
        Modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 16.dp else 22.dp)).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Ico.SHARE, if (s.isTag) s.text else s.downText, 22.dp)
        Label("Бърз начин: в браузъра или в приложението на магазина натисни „Сподели“ → Ценомер.", s.muted, 13, modifier = Modifier.width(260.dp).weight(1f))
    }
}
