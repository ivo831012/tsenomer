package bg.anastasov.tsenomer.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.Product
import bg.anastasov.tsenomer.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbCache {
    private val cache = LruCache<String, ImageBitmap>(80)
    fun peek(key: String): ImageBitmap? = cache.get(key)
    fun load(id: String, key: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        val f = Repo.thumbFile(id)
        if (!f.exists()) return null
        val b = BitmapFactory.decodeFile(f.path)?.asImageBitmap() ?: return null
        cache.put(key, b)
        return b
    }
}

/** The small product picture, or the shop's first letter while there is none. */
@Composable
fun Thumb(p: Product, size: Dp, shape: Shape, modifier: Modifier = Modifier, bordered: Boolean = false) {
    val s = LocalSkin.current
    val key = "${p.id}:${p.thumb}"
    val bmp by produceState(initialValue = if (p.thumb == 0L) null else ThumbCache.peek(key), key) {
        if (p.thumb != 0L && value == null) value = withContext(Dispatchers.IO) { ThumbCache.load(p.id, key) }
    }
    Box(
        modifier.size(size).clip(shape).background(if (bmp != null) Color.White else s.soft)
            .then(if (bordered) Modifier.border(1.5.dp, s.ink, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(b, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(size * 0.07f))
        } else {
            Text(
                p.store.firstOrNull()?.uppercase() ?: "•",
                style = TextStyle(fontFamily = s.display, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp, color = s.muted)
            )
        }
    }
}

/** A small dialog with one input field. */
@Composable
fun InputDialog(
    title: String, hint: String, initial: String, placeholder: String, number: Boolean = false, suffix: String? = null,
    confirm: String = "Запази", onDismiss: () -> Unit, onSave: (String) -> Unit
) {
    val s = LocalSkin.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = s.bg,
        shape = RoundedCornerShape(if (s.isTag) 18.dp else 26.dp),
        title = {
            Text(title, style = TextStyle(fontFamily = s.display, fontWeight = if (s.isTag) FontWeight.ExtraBold else FontWeight.Normal,
                fontSize = if (s.isTag) 18.sp else 22.sp, color = s.text))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (hint.isNotBlank()) Label(hint, s.muted, 14)
                Field(text, { text = it }, placeholder, keyboardNumber = number, suffix = suffix, text = !number)
            }
        },
        confirmButton = {
            TextButton({ if (text.isNotBlank()) onSave(text.trim()) }) {
                Label(confirm, if (s.isTag) s.text else s.downText, 15, FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onDismiss) { Label("Отказ", s.muted, 15, FontWeight.Medium) } }
    )
}
