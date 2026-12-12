package bg.anastasov.tsenomer.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import bg.anastasov.tsenomer.data.UpdateInfo
import bg.anastasov.tsenomer.data.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Release notes without the technical lines. */
fun cleanNotes(raw: String): String = raw.lines()
    .filterNot { it.startsWith("Co-Authored-By") || it.startsWith("Claude-Session") || it.startsWith("Свали Tsenomer.apk") }
    .joinToString("\n").trim()

object Updates {
    fun check(ctx: Context, ui: UiState, scope: CoroutineScope, silent: Boolean) {
        if (ui.updChecking) return
        scope.launch {
            ui.updChecking = true
            val u = Updater.check(ctx)
            ui.update = u
            ui.updChecked = true
            ui.updChecking = false
            if (!silent && u == null) ui.toast = "Имаш последната версия"
        }
    }

    fun install(ctx: Context, ui: UiState, scope: CoroutineScope) {
        val u = ui.update ?: return
        if (ui.updProgress != null) return
        if (!Updater.canInstall(ctx)) {
            ui.toast = "Разреши на Ценомер да инсталира обновления и натисни пак"
            Updater.openInstallPermission(ctx); return
        }
        scope.launch {
            ui.updProgress = 0f
            val f = Updater.download(ctx, u) { ui.updProgress = it }
            ui.updProgress = null
            if (f != null) Updater.install(ctx, f) else ui.toast = "Свалянето не успя — провери интернета"
        }
    }
}

/** The "new version" card: shown in settings and as a banner on the home screen. */
@Composable
fun UpdateCard(u: UpdateInfo, progress: Float?, onInstall: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val s = LocalSkin.current
    val bg = if (s.isTag) s.accent else s.hero
    val fg = if (s.isTag) androidx.compose.ui.graphics.Color(0xFF1B1B1B) else s.onHero
    val dim = if (s.isTag) androidx.compose.ui.graphics.Color(0xFF3D3A34) else s.heroMuted
    Column(
        modifier.fillMaxWidth().card(s, RoundedCornerShape(if (s.isTag) 16.dp else 20.dp), bg)
            .tap(scaleTo = 0.98f, onClick = onInstall).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.clip(CircleShape).background(fg.copy(alpha = 0.12f)).padding(8.dp)) { Icon(Ico.DOWN, fg, 18.dp, stroke = 2.4f) }
            Column(Modifier.weight(1f)) {
                Label("Нова версия ${u.version}", fg, 15, FontWeight.Bold)
                Label(if (progress != null) "Свалям… ${(progress * 100).toInt()}%" else "Докосни, за да обновиш · продуктите остават", dim, 13)
            }
        }
        val notes = cleanNotes(u.notes)
        if (!compact && notes.isNotBlank()) Label(notes, dim, 13)
        if (progress != null) {
            val p by animateFloatAsState(progress, label = "upd")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(fg.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(fg))
            }
        }
    }
}
