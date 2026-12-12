package bg.anastasov.tsenomer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.BuildConfig
import bg.anastasov.tsenomer.data.Checker
import bg.anastasov.tsenomer.data.FetchError
import bg.anastasov.tsenomer.data.FailKind
import bg.anastasov.tsenomer.data.Fetch
import bg.anastasov.tsenomer.data.Bg
import bg.anastasov.tsenomer.data.Fmt
import bg.anastasov.tsenomer.data.PriceFetcher
import bg.anastasov.tsenomer.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    keyboardNumber: Boolean = false, suffix: String? = null, trailing: (@Composable () -> Unit)? = null,
    text: Boolean = false
) {
    val s = LocalSkin.current
    val shape = RoundedCornerShape(if (s.isTag) 14.dp else 16.dp)
    Row(
        modifier.fillMaxWidth().height(54.dp).clip(shape).background(if (s.isTag) s.surface else s.soft)
            .then(if (s.isTag) Modifier.border(2.dp, s.ink, shape) else Modifier)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, maxLines = 1, style = TextStyle(fontFamily = s.body, fontSize = 15.sp, color = s.muted))
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(fontFamily = s.body, fontSize = 15.sp, color = s.text),
                cursorBrush = SolidColor(if (s.isTag) s.text else s.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = when { keyboardNumber -> KeyboardType.Decimal; text -> KeyboardType.Text; else -> KeyboardType.Uri },
                    capitalization = if (text) androidx.compose.ui.text.input.KeyboardCapitalization.Sentences else androidx.compose.ui.text.input.KeyboardCapitalization.None
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (suffix != null) Label(suffix, s.muted, 15, modifier = Modifier.padding(horizontal = 8.dp))
        trailing?.invoke()
    }
}

private sealed interface AddStep {
    data object Input : AddStep
    data object Loading : AddStep
    data class Found(val url: String, val r: PriceFetcher.Result) : AddStep
    data class Manual(val url: String) : AddStep
}

/** A readable guess of the product name from its link: ".../tibast-zavesi-2br" → "Tibast zavesi 2br". */
private fun nameFromUrl(url: String): String {
    val seg = runCatching { java.net.URI(url).path }.getOrNull()?.trimEnd('/')?.substringAfterLast('/') ?: return ""
    return seg.substringBeforeLast('.').replace(Regex("[-_+]+"), " ").replace(Regex("\\b\\d{5,}\\b"), "").trim()
        .replaceFirstChar { it.uppercase() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(ui: UiState, onDone: () -> Unit) {
    val s = LocalSkin.current
    val ctx = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var link by remember { mutableStateOf(ui.addLink) }
    var step by remember { mutableStateOf<AddStep>(AddStep.Input) }
    var error by remember { mutableStateOf<String?>(null) }
    var canManual by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var manualPrice by remember { mutableStateOf("") }

    fun close() {
        scope.launch { state.hide() }.invokeOnCompletion { onDone() }
    }

    fun normalized(): String? =
        PriceFetcher.extractUrl(link) ?: link.trim().let { if (it.contains('.') && !it.contains(' ')) "https://$it" else null }

    fun check() {
        val url = normalized()
        if (url == null) { error = "Това не прилича на линк към продукт"; canManual = false; return }
        if (Repo.products.value.any { it.url == url }) { error = "Вече следиш този продукт"; canManual = false; return }
        error = null; canManual = false; slow = false
        step = AddStep.Loading
        scope.launch {
            try {
                val r = Fetch.product(ctx, url)
                name = r.name
                step = AddStep.Found(url, r)
            } catch (e: Exception) {
                val fe = e as? FetchError
                error = fe?.message ?: "Нещо се обърка. Опитай пак."
                canManual = fe?.kind != FailKind.NET
                step = AddStep.Input
            }
        }
    }

    fun added(p: bg.anastasov.tsenomer.data.Product, image: String?) {
        if (image != null) Bg.scope.launch {
            if (Fetch.saveThumb(ctx.applicationContext, p.id, image)) Repo.update(p.id) { it.copy(thumb = System.currentTimeMillis()) }
        }
        ui.toast = "Следя цената · ще проверявам на всеки ${Repo.settings.value.hours} ч"
        close()
    }

    LaunchedEffect(Unit) {
        if (link.isBlank()) clip.getText()?.text?.let { PriceFetcher.extractUrl(it) }?.let { link = it }
        if (ui.addLink.isNotBlank()) check()
    }
    LaunchedEffect(step) {
        if (step == AddStep.Loading) { kotlinx.coroutines.delay(4000); slow = true }
    }

    ModalBottomSheet(
        onDismissRequest = onDone, sheetState = state,
        containerColor = s.bg, contentColor = s.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(40.dp, 4.dp).clip(CircleShape).background(s.muted.copy(alpha = 0.4f))) }
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Следи нов продукт",
                style = TextStyle(fontFamily = s.display, fontWeight = if (s.isTag) FontWeight.ExtraBold else FontWeight.Normal,
                    fontSize = if (s.isTag) 20.sp else 24.sp, color = s.text)
            )
            AnimatedContent(
                targetState = step,
                transitionSpec = { (fadeIn() + scaleIn(spring(0.7f, 400f), initialScale = 0.94f)).togetherWith(fadeOut()) },
                contentKey = { when (it) { is AddStep.Found -> 1; is AddStep.Manual -> 2; else -> 0 } },
                label = "add"
            ) { st ->
                when (st) {
                    AddStep.Input, AddStep.Loading -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("Постави линка към продукта от сайта на магазина. Ще намеря името и цената сам.", s.muted, 14)
                        Field(link, { link = it; error = null; canManual = false }, "https://…", trailing = {
                            if (link.isEmpty()) Label("Постави", if (s.isTag) s.text else s.downText, 14, FontWeight.Bold,
                                Modifier.tap { clip.getText()?.text?.let { link = PriceFetcher.extractUrl(it) ?: it } }.padding(10.dp))
                            else Box(Modifier.size(40.dp).tap { link = "" }, contentAlignment = Alignment.Center) { Icon(Ico.CLOSE, s.muted, 18.dp) }
                        })
                        if (error != null) Label(error!!, s.upText, 13, FontWeight.Medium)
                        if (st == AddStep.Loading && slow) Label("Сайтът е по-упорит — отварям го в скрит браузър…", s.muted, 13)
                        ActionButton(
                            if (st == AddStep.Loading) "Търся цената…" else if (error != null) "Опитай пак" else "Намери цената", Ico.LINK, { check() },
                            Modifier.align(Alignment.CenterHorizontally), loading = st == AddStep.Loading, enabled = link.isNotBlank(), fill = true
                        )
                        if (canManual && st == AddStep.Input) {
                            val url = normalized()
                            if (url != null) Label("Добави го и въведи цената сам", if (s.isTag) s.text else s.downText, 14, FontWeight.Bold,
                                Modifier.align(Alignment.CenterHorizontally).tap {
                                    name = nameFromUrl(url); manualPrice = ""; step = AddStep.Manual(url)
                                }.padding(10.dp))
                        }
                    }
                    is AddStep.Found -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            Modifier.fillMaxWidth().card(s, if (s.isTag) TagShape else RoundedCornerShape(22.dp), s.hero)
                                .padding(start = if (s.isTag) 22.dp else 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val fg = s.onHero
                            val dim = s.heroMuted
                            Label("НАМЕРИХ ГО · ${PriceFetcher.storeOf(st.url)}", dim, 12)
                            Text(Fmt.price(st.r.price, st.r.currency), style = TextStyle(fontFamily = s.display,
                                fontWeight = if (s.isTag) FontWeight.ExtraBold else FontWeight.Normal, fontSize = 32.sp, color = fg))
                        }
                        Label("Име (можеш да го смениш)", s.muted, 13)
                        Field(name, { name = it }, st.r.name, text = true)
                        Label("Целева цена (по желание) — ще ти кажа специално, щом падне до нея.", s.muted, 13)
                        Field(target, { target = it }, "напр. ${Fmt.priceShort((st.r.price * 0.85).toInt().toDouble(), st.r.currency).substringBeforeLast(' ')}",
                            keyboardNumber = true, suffix = Fmt.symbol(st.r.currency))
                        ActionButton("Следи цената", Ico.CHECK, {
                            val t = PriceFetcher.number(target)?.takeIf { it > 0 }
                            added(Repo.add(st.url, st.r, t, name), st.r.image)
                        }, Modifier.align(Alignment.CenterHorizontally), fill = true)
                        Label("Друг линк", s.muted, 14, FontWeight.Medium,
                            Modifier.align(Alignment.CenterHorizontally).tap { step = AddStep.Input; link = "" }.padding(10.dp))
                    }
                    is AddStep.Manual -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Label("Сайтът не дава цената на приложението. Добави продукта и въведи цената сам — " +
                            "ще продължа да опитвам при всяка проверка, а от продукта можеш да я обновяваш с едно докосване.", s.muted, 14)
                        Label("Име", s.muted, 13)
                        Field(name, { name = it }, "напр. Храна за риби 400 г", text = true)
                        Label("Цена сега", s.muted, 13)
                        Field(manualPrice, { manualPrice = it }, "напр. 12,99", keyboardNumber = true, suffix = "€")
                        val price = PriceFetcher.number(manualPrice)
                        ActionButton("Следи цената", Ico.CHECK, {
                            val r = PriceFetcher.Result(name.trim(), price!!, "EUR")
                            added(Repo.add(st.url, r, null, name), null)
                        }, Modifier.align(Alignment.CenterHorizontally), enabled = name.isNotBlank() && price != null && price > 0, fill = true)
                        Label("Назад", s.muted, 14, FontWeight.Medium,
                            Modifier.align(Alignment.CenterHorizontally).tap { step = AddStep.Input }.padding(10.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(ui: UiState, onDismiss: () -> Unit) {
    val s = LocalSkin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st by Repo.settings.collectAsState()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var batteryTick by remember { mutableIntStateOf(0) }
    val ignoring = remember(batteryTick) {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = state,
        containerColor = s.bg, contentColor = s.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(40.dp, 4.dp).clip(CircleShape).background(s.muted.copy(alpha = 0.4f))) }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Настройки", style = TextStyle(fontFamily = s.display, fontWeight = if (s.isTag) FontWeight.ExtraBold else FontWeight.Normal,
                fontSize = if (s.isTag) 20.sp else 24.sp, color = s.text))

            Section("Визия")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkinCard("Спокоен", "c", st.skin == "c", Modifier.weight(1f)) { Repo.setSettings { it.copy(skin = "c") } }
                SkinCard("Етикет", "b", st.skin == "b", Modifier.weight(1f)) { Repo.setSettings { it.copy(skin = "b") } }
                SkinCard("Нощен полет", "d", st.skin == "d", Modifier.weight(1f)) { Repo.setSettings { it.copy(skin = "d") } }
            }
            Segmented(listOf("auto" to "Автоматично", "light" to "Светло", "dark" to "Тъмно"), st.mode) { v -> Repo.setSettings { it.copy(mode = v) } }

            Section("Проверявай цените на всеки")
            Segmented(listOf("1" to "1 ч", "3" to "3 ч", "6" to "6 ч", "12" to "12 ч"), st.hours.toString()) { v ->
                Repo.setSettings { it.copy(hours = v.toInt()) }
                Checker.schedule(ctx)
            }

            Section("Известявай ме")
            Toggle("Когато поевтинее", st.notifyDown) { v -> Repo.setSettings { it.copy(notifyDown = v) } }
            Toggle("Когато поскъпне", st.notifyUp) { v -> Repo.setSettings { it.copy(notifyUp = v) } }
            Label("Само при промяна поне с", s.muted, 13)
            Segmented(listOf("0" to "всяка", "3" to "3%", "5" to "5%", "10" to "10%"), st.minPercent.toString()) { v ->
                Repo.setSettings { it.copy(minPercent = v.toInt()) }
            }
            Label("Целевата цена винаги идва като известие.", s.muted, 12)

            Section("Работа във фонов режим")
            Column(
                Modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 16.dp else 20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Ico.BATTERY, if (ignoring) s.downText else s.upText, 22.dp)
                    Label(if (ignoring) "Пестенето на батерия не спира Ценомер" else "Телефонът може да спира проверките", s.text, 14, FontWeight.Bold, Modifier.weight(1f))
                }
                Label(
                    "На Xiaomi: Настройки → Приложения → Ценомер → Пестене на батерия → „Без ограничения“ и включи „Автоматично стартиране“. Иначе проверките спират, щом затвориш приложението.",
                    s.muted, 13
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!ignoring) GhostButton("Разреши", Ico.CHECK, {
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
                        }
                        batteryTick++
                    }, Modifier.weight(1f))
                    GhostButton("Настройки", Ico.SLIDERS, {
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                        }
                    }, Modifier.weight(1f))
                }
            }

            Section("Обновяване")
            val u = ui.update
            if (u != null) UpdateCard(u, ui.updProgress, { Updates.install(ctx, ui, scope) })
            else GhostButton(
                when { ui.updChecking -> "Проверявам…"; ui.updChecked -> "Имаш последната версия · провери пак"; else -> "Провери за нова версия" },
                Ico.REFRESH, { Updates.check(ctx, ui, scope, silent = false) }, Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Label("Ценомер · версия ${BuildConfig.VERSION_NAME}", s.muted, 12, FontWeight.Medium)
                Label("Разработено от Ивайло Анастасов", s.muted, 12)
            }
        }
    }
    LaunchedEffect(Unit) { batteryTick++ }
}

@Composable
private fun Section(text: String) {
    val s = LocalSkin.current
    Text(text.uppercase(), modifier = Modifier.padding(top = 6.dp), style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp, color = s.muted))
}

@Composable
private fun SkinCard(title: String, id: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalSkin.current
    val preview = Skins.pick(id, id == "d")
    val shape = RoundedCornerShape(18.dp)
    val ring by animateColorAsState(if (selected) (if (s.isTag) s.ink else s.accent) else Color.Transparent, label = "ring")
    Column(
        modifier.tap(onClick = onClick).clip(shape).border(2.5.dp, ring, shape).background(preview.bg).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // mini preview of the look
        if (id == "d") {
            Box(Modifier.width(54.dp).height(26.dp)) {
                Text("−48 €", style = TextStyle(fontFamily = Oswald, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = preview.text))
            }
            Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp)).background(preview.surface).border(1.dp, preview.edge, RoundedCornerShape(8.dp)))
            Box(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(preview.accent))
        } else if (id == "c") {
            Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(preview.ink).padding(8.dp)) {
                Box(Modifier.width(40.dp).height(6.dp).clip(CircleShape).background(preview.heroLine))
            }
            Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp)).background(Color.White))
            Box(Modifier.align(Alignment.CenterHorizontally).width(70.dp).height(16.dp).clip(CircleShape).background(preview.accent))
        } else {
            Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(preview.ink))
            Box(Modifier.fillMaxWidth().height(22.dp).hardShadow(TagShape, 2.dp, preview.ink).clip(TagShape).background(Color.White).border(1.5.dp, preview.ink, TagShape))
            Box(Modifier.fillMaxWidth().height(16.dp).hardShadow(RoundedCornerShape(6.dp), 2.dp, preview.ink).clip(RoundedCornerShape(6.dp)).background(preview.accent).border(1.5.dp, preview.ink, RoundedCornerShape(6.dp)))
        }
        Text(title, maxLines = 1, style = TextStyle(fontFamily = preview.display,
            fontWeight = when (id) { "b" -> FontWeight.ExtraBold; "d" -> FontWeight.Medium; else -> FontWeight.Normal },
            fontSize = if (id == "b") 13.sp else 15.sp, color = preview.text))
    }
}

@Composable
private fun Segmented(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    val s = LocalSkin.current
    val shape = RoundedCornerShape(if (s.isTag) 14.dp else 999.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (s.isTag) s.surface else s.soft)
            .then(if (s.isTag) Modifier.border(2.dp, s.ink, shape) else Modifier).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (v, label) ->
            val sel = v == value
            val bg by animateColorAsState(if (sel) (if (s.isTag) s.accent else s.ink) else Color.Transparent, label = "seg")
            val fg by animateColorAsState(if (sel) (if (s.isTag) Color(0xFF1B1B1B) else s.onInk) else s.text, label = "segT")
            Box(
                Modifier.weight(1f).height(40.dp).tap { onPick(v) }.clip(RoundedCornerShape(if (s.isTag) 10.dp else 999.dp)).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = fg))
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val s = LocalSkin.current
    val track by animateColorAsState(if (on) (if (s.isTag) s.accent else s.ink) else s.soft, label = "track")
    val knobX by androidx.compose.animation.core.animateDpAsState(if (on) 22.dp else 2.dp, spring(0.6f, 500f), label = "knob")
    Row(Modifier.fillMaxWidth().tap(scaleTo = 0.98f) { onChange(!on) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(label, s.text, 15, FontWeight.Medium, Modifier.weight(1f))
        Box(
            Modifier.size(48.dp, 28.dp).clip(CircleShape).background(track)
                .then(if (s.isTag) Modifier.border(2.dp, s.ink, CircleShape) else Modifier)
        ) {
            Box(Modifier.padding(start = knobX, top = 3.dp).size(22.dp).clip(CircleShape).background(if (s.isTag) s.ink else if (on) s.onInk else Color.White))
        }
    }
}
