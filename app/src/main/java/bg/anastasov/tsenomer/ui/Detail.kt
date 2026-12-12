package bg.anastasov.tsenomer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.PriceFetcher
import bg.anastasov.tsenomer.data.Product
import bg.anastasov.tsenomer.data.Repo

@Composable
fun Detail(p: Product, ui: UiState, a: Actions, onBack: () -> Unit, onDeleted: () -> Unit) {
    val s = LocalSkin.current
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var shareMenu by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val checking = ui.checkingId == p.id

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton(Ico.BACK, "Назад", onBack)
            Label(p.store, s.muted, 14, FontWeight.Medium)
            Box {
                RoundButton(Ico.SHARE, "Сподели", { shareMenu = true })
                DropdownMenu(
                    expanded = shareMenu, onDismissRequest = { shareMenu = false },
                    containerColor = s.surface, shape = RoundedCornerShape(if (s.isTag) 14.dp else 18.dp)
                ) {
                    DropdownMenuItem(
                        text = { Label("Снимка с графиката", s.text, 15, FontWeight.Medium) },
                        leadingIcon = { Icon(Ico.TAG, s.text, 18.dp) },
                        onClick = { shareMenu = false; runCatching { Share.image(ctx, p, s) }.onFailure { ui.toast = "Не успях да направя снимката" } }
                    )
                    DropdownMenuItem(
                        text = { Label("Само линка", s.text, 15, FontWeight.Medium) },
                        leadingIcon = { Icon(Ico.LINK, s.text, 18.dp) },
                        onClick = { shareMenu = false; Share.link(ctx, p) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Thumb(p, 84.dp, RoundedCornerShape(if (s.isTag) 14.dp else 22.dp), bordered = s.isTag)
                Row(Modifier.weight(1f).tap(scaleTo = 0.98f) { renaming = true }, verticalAlignment = Alignment.Top) {
                    Text(p.name, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), style = TextStyle(
                        fontFamily = s.display, fontWeight = if (s.isTag) FontWeight.Bold else FontWeight.Normal,
                        fontSize = if (s.isTag) 18.sp else 22.sp, lineHeight = if (s.isTag) 24.sp else 28.sp, color = s.text
                    ))
                    Icon(Ico.PEN, s.muted, 16.dp, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedContent(
                    targetState = Fmt.price(p.price, p.currency),
                    transitionSpec = { (slideInVertically(spring(0.7f, 400f)) { it } + fadeIn()).togetherWith(slideOutVertically { -it } + fadeOut()) },
                    label = "price"
                ) { t ->
                    Text(t, style = TextStyle(
                        fontFamily = s.display, fontWeight = if (s.isTag) FontWeight.ExtraBold else FontWeight.Normal,
                        fontSize = if (s.isTag) 32.sp else 40.sp, color = if (s.isTag || s.dark) s.text else s.ink
                    ))
                }
                Pill(Fmt.delta(p), s.trendBg(p.trend), s.trendText(p.trend))
            }
        }

        // Chart
        val chartBg = if (s.isTag) s.surface else s.ink
        val line = if (s.isTag) s.text else s.heroLine
        val fill = if (s.isTag) s.accent.copy(alpha = 0.55f) else s.heroLine.copy(alpha = 0.22f)
        val faint = if (s.isTag) s.muted else s.inkMuted
        Column(Modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 18.dp else 24.dp), chartBg).padding(vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Label("ИСТОРИЯ НА ЦЕНАТА", faint, 12)
                Label("от ${Fmt.date(p.addedAt)}", faint, 12)
            }
            val from = minOf(p.history.first().t - 3600_000L * 6, now - 3600_000L * 12)
            PriceChart(p.history, from, now, line, fill, Modifier.fillMaxWidth().height(150.dp).padding(top = 10.dp), dot = if (s.isTag) s.text else s.onInk)
        }

        // Stats
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Най-ниска", Fmt.price(p.minPrice, p.currency), Modifier.weight(1f))
            Stat("Най-висока", Fmt.price(p.maxPrice, p.currency), Modifier.weight(1f))
            Stat("Проверено", if (checking) "сега…" else Fmt.ago(p.lastChecked), Modifier.weight(1f))
        }

        AnimatedVisibility(p.error != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(s.upBg).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(s.upDot))
                Label("Последната проверка не успя: ${p.error ?: ""}. Ще опитам пак при следващата проверка.", s.upText, 13)
            }
        }

        // Target price
        Column(Modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 16.dp else 22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Ico.TARGET, if (s.isTag) s.text else s.downText, 22.dp)
                Column(Modifier.weight(1f)) {
                    Label("Целева цена", s.text, 15, FontWeight.Bold)
                    Label(
                        p.target?.let { "Ще ти кажа, щом падне до ${Fmt.price(it, p.currency)}" } ?: "Не е зададена — известявам при всяка промяна",
                        s.muted, 13
                    )
                }
                Label(if (editTarget) "Затвори" else if (p.target == null) "Задай" else "Промени",
                    if (s.isTag) s.text else s.downText, 14, FontWeight.Bold, Modifier.tap { editTarget = !editTarget }.padding(8.dp))
            }
            AnimatedVisibility(editTarget, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                TargetEditor(p.target, p.currency, onSave = { t ->
                    Repo.update(p.id) { it.copy(target = t) }
                    editTarget = false
                    ui.toast = if (t == null) "Целевата цена е махната" else "Целева цена: ${Fmt.price(t, p.currency)}"
                })
            }
        }

        // History list
        if (p.history.size > 1) {
            Column(Modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 16.dp else 22.dp)).padding(horizontal = 16.dp, vertical = 6.dp)) {
                val rev = p.history.asReversed()
                rev.forEachIndexed { i, pt ->
                    val prev = rev.getOrNull(i + 1)
                    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(Fmt.dateTime(pt.t), s.muted, 13, modifier = Modifier.weight(1f))
                        if (prev != null) {
                            val d = pt.p - prev.p
                            Label((if (d < 0) "↓ " else "↑ ") + Fmt.money(d, p.currency), if (d < 0) s.downText else s.upText, 13, FontWeight.Medium,
                                Modifier.padding(end = 12.dp))
                        } else Label("добавен", s.muted, 13, modifier = Modifier.padding(end = 12.dp))
                        Label(Fmt.price(pt.p, p.currency), s.text, 14, FontWeight.Bold)
                    }
                    if (i < rev.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(s.soft))
                }
            }
        }

        ActionButton("Провери сега", Ico.REFRESH, { a.checkOne(p.id) }, Modifier.align(Alignment.CenterHorizontally), loading = checking, fill = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("В магазина", Ico.OPEN, { open(ctx, p.url) }, Modifier.weight(1f))
            GhostButton("Ръчна цена", Ico.PEN, { manual = true }, Modifier.weight(1f))
        }
        Label("Спри да следя този продукт", s.upText, 14, FontWeight.Bold,
            Modifier.align(Alignment.CenterHorizontally).tap { confirm = true }.padding(10.dp))
        Spacer(Modifier.height(8.dp))
    }

    if (renaming) InputDialog(
        title = "Ново име", hint = "", initial = p.name, placeholder = "Име на продукта",
        onDismiss = { renaming = false },
        onSave = { n -> Repo.update(p.id) { it.copy(name = n) }; renaming = false; ui.toast = "Името е сменено" }
    )
    if (manual) InputDialog(
        title = "Цена сега", hint = "Видя ли друга цена в магазина? Запиши я и ще я сложа в историята.",
        initial = "", placeholder = Fmt.price(p.price, p.currency).substringBeforeLast(' '), number = true, suffix = Fmt.symbol(p.currency),
        onDismiss = { manual = false },
        onSave = { t ->
            val v = PriceFetcher.number(t)
            if (v != null && v > 0) {
                val now2 = System.currentTimeMillis()
                Repo.update(p.id) { cur ->
                    cur.copy(
                        history = if (kotlin.math.abs(cur.price - v) >= 0.005) cur.history + bg.anastasov.tsenomer.data.PricePoint(now2, v) else cur.history,
                        lastChecked = now2, error = null
                    )
                }
                ui.toast = "Записах ${Fmt.price(v, p.currency)}"
            }
            manual = false
        }
    )

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = s.surface,
            title = { Text("Да спра ли да следя?", style = TextStyle(fontFamily = s.display, fontSize = 20.sp, color = s.text)) },
            text = { Label("„${p.name}“ и историята на цената му ще бъдат изтрити.", s.muted, 14) },
            confirmButton = { TextButton({ confirm = false; onDeleted() }) { Label("Спри", s.upText, 15, FontWeight.Bold) } },
            dismissButton = { TextButton({ confirm = false }) { Label("Отказ", s.text, 15, FontWeight.Medium) } }
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    val s = LocalSkin.current
    Column(modifier.card(s, RoundedCornerShape(if (s.isTag) 14.dp else 18.dp)).padding(horizontal = 12.dp, vertical = 12.dp)) {
        Label(label, s.muted, 12)
        Spacer(Modifier.height(2.dp))
        Label(value, s.text, 14, FontWeight.Bold)
    }
}

@Composable
private fun TargetEditor(current: Double?, currency: String, onSave: (Double?) -> Unit) {
    val s = LocalSkin.current
    var text by remember { mutableStateOf(current?.let { Fmt.price(it, currency).substringBeforeLast(' ') } ?: "") }
    val value = PriceFetcher.number(text)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(text, { text = it }, "напр. 499", keyboardNumber = true, suffix = Fmt.symbol(currency))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton("Запази", Ico.CHECK, { onSave(value) }, Modifier.weight(1f), enabled = value != null && value > 0, fill = true)
            if (current != null) GhostButton("Махни", null, { onSave(null) })
        }
    }
}

fun open(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
