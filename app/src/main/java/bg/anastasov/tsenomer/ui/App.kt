package bg.anastasov.tsenomer.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.Incoming
import bg.anastasov.tsenomer.data.Checker
import bg.anastasov.tsenomer.data.Repo
import bg.anastasov.tsenomer.data.Trend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class UiState {
    var openId by mutableStateOf<String?>(null)
    var showAdd by mutableStateOf(false)
    var addLink by mutableStateOf("")
    var showSettings by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var checkingId by mutableStateOf<String?>(null)
    var filter by mutableStateOf<Trend?>(null)
    var toast by mutableStateOf<String?>(null)
    var update by mutableStateOf<bg.anastasov.tsenomer.data.UpdateInfo?>(null)
    var updChecking by mutableStateOf(false)
    var updChecked by mutableStateOf(false)
    var updProgress by mutableStateOf<Float?>(null)
}

@Composable
fun App(onDark: (Boolean) -> Unit) {
    val settings by Repo.settings.collectAsState()
    val products by Repo.products.collectAsState()
    val dark = when (settings.mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val skin = Skins.pick(settings.skin, dark)
    SideEffect { onDark(dark) }

    val ui = remember { UiState() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !Repo.settings.value.askedNotif) {
            Repo.setSettings { it.copy(askedNotif = true) }
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Shared link / tapped notification
    LaunchedEffect(Incoming.link) {
        Incoming.link?.let { ui.addLink = it; ui.showAdd = true; Incoming.link = null }
    }
    LaunchedEffect(Incoming.productId) {
        Incoming.productId?.let { id -> if (products.any { it.id == id }) ui.openId = id; Incoming.productId = null }
    }
    LaunchedEffect(Unit) { Updates.check(ctx, ui, scope, silent = true) }
    LaunchedEffect(ui.toast) { if (ui.toast != null) { delay(2600); ui.toast = null } }

    val actions = remember {
        object : Actions {
            override fun refreshAll() {
                if (ui.refreshing) return
                scope.launch {
                    ui.refreshing = true
                    val before = Repo.products.value.associate { it.id to it.price }
                    Checker.checkAll(ctx, notify = false)
                    val after = Repo.products.value
                    val changed = after.count { p -> before[p.id]?.let { kotlin.math.abs(it - p.price) > 0.004 } == true }
                    val errors = after.count { it.error != null }
                    ui.toast = when {
                        after.isEmpty() -> null
                        changed > 0 -> "Промяна при ${bg.anastasov.tsenomer.data.Fmt.products(changed)}"
                        errors > 0 -> "Проверено · $errors с проблем"
                        else -> "Всичко е проверено · без промени"
                    }
                    ui.refreshing = false
                }
            }
            override fun checkOne(id: String) {
                val p = Repo.products.value.firstOrNull { it.id == id } ?: return
                scope.launch {
                    ui.checkingId = id
                    val old = p.price
                    val n = Checker.checkOne(ctx, p, notify = false)
                    ui.toast = when {
                        n.error != null -> n.error
                        kotlin.math.abs(n.price - old) > 0.004 -> "Новата цена е ${bg.anastasov.tsenomer.data.Fmt.price(n.price, n.currency)}"
                        else -> "Цената е същата"
                    }
                    ui.checkingId = null
                }
            }
            override fun open(id: String) { ui.openId = id }
            override fun add() { ui.addLink = ""; ui.showAdd = true }
            override fun settings() { ui.showSettings = true }
            override fun added() { askNotifications() }
        }
    }

    val scheme = if (dark) darkColorScheme(primary = skin.downText, surface = skin.surface, background = skin.bg, onSurface = skin.text)
    else lightColorScheme(primary = skin.ink, surface = skin.surface, background = skin.bg, onSurface = skin.text)

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalSkin provides skin) {
            Box(Modifier.fillMaxSize().background(skin.bg)) {
                val current = ui.openId?.let { id -> products.firstOrNull { it.id == id } }
                AnimatedContent(
                    targetState = current?.id,
                    transitionSpec = {
                        if (targetState != null) (slideInHorizontally(spring(0.85f, 380f)) { it / 3 } + fadeIn(tween(220)))
                            .togetherWith(fadeOut(tween(160)))
                        else (fadeIn(tween(220))).togetherWith(slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)))
                    },
                    label = "screen"
                ) { id ->
                    val p = id?.let { pid -> products.firstOrNull { it.id == pid } }
                    if (p == null) {
                        when (skin.id) {
                            "b" -> HomeTag(products, ui, actions)
                            "d" -> HomeNight(products, ui, actions)
                            else -> HomeCalm(products, ui, actions)
                        }
                    } else {
                        Detail(p, ui, actions, onBack = { ui.openId = null }, onDeleted = {
                            ui.openId = null
                            scope.launch { delay(250); Repo.remove(p.id); ui.toast = "Спрях да следя продукта" }
                        })
                    }
                }

                // New version banner (home screen only)
                AnimatedVisibility(
                    visible = ui.update != null && ui.openId == null && !ui.showSettings,
                    enter = slideInVertically(spring(0.7f, 400f)) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 96.dp)
                ) {
                    ui.update?.let { u -> UpdateCard(u, ui.updProgress, { Updates.install(ctx, ui, scope) }, compact = true) }
                }

                // Toast
                AnimatedVisibility(
                    visible = ui.toast != null,
                    enter = slideInVertically(spring(0.6f, 500f)) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (ui.update != null && ui.openId == null) 190.dp else 96.dp, start = 24.dp, end = 24.dp)
                ) {
                    val text = remember(ui.toast) { ui.toast ?: "" }
                    Box(
                        Modifier.card(skin, RoundedCornerShape(16.dp), skin.ink)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(text, style = TextStyle(fontFamily = skin.body, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = skin.onInk))
                    }
                }
            }

            if (ui.showAdd) AddSheet(ui, onDone = { ui.showAdd = false; actions.added() })
            if (ui.showSettings) SettingsSheet(ui, onDismiss = { ui.showSettings = false })
        }
    }

    BackHandler(enabled = ui.openId != null) { ui.openId = null }
}

interface Actions {
    fun refreshAll()
    fun checkOne(id: String)
    fun open(id: String)
    fun add()
    fun settings()
    fun added()
}
