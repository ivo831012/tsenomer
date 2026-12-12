package bg.anastasov.tsenomer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Stroke icons drawn from 24×24 path data (same shapes as in the design). */
enum class Ico(vararg val paths: String) {
    REFRESH("M21 12a9 9 0 1 1-3-6.7L21 8", "M21 3L21 8L16 8"),
    BELL("M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.9 1.9 0 0 0 3.4 0"),
    PLUS("M12 5L12 19", "M5 12L19 12"),
    TAG("M20.6 13.4L13.4 20.6a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z", "M8 6.4a1.6 1.6 0 1 0 0.01 0z"),
    BACK("M15 18L9 12L15 6"),
    LINK("M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1", "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"),
    OPEN("M14 4h6v6", "M20 4L11 13", "M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"),
    TRASH("M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3"),
    TARGET("M12 3a9 9 0 1 0 0.01 0z", "M12 8a4 4 0 1 0 0.01 0z", "M12 11.5a0.5 0.5 0 1 0 0.01 0z"),
    SLIDERS("M4 6h10", "M18 6h2", "M16 4v4", "M4 12h4", "M12 12h8", "M10 10v4", "M4 18h12", "M20 18h0", "M18 16v4"),
    CLOSE("M6 6L18 18", "M18 6L6 18"),
    CHECK("M5 12.5L10 17L19 7"),
    PASTE("M9 4h6v3H9z", "M15 5h2a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2h2"),
    BATTERY("M3 8h15v8H3z", "M21 11v2", "M7 11v2", "M11 11v2"),
    SHARE("M12 3v12", "M7 8l5-5 5 5", "M5 13v6a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-6"),
    DOWN("M6 9l6 6 6-6"),
    EDIT("M4 20h4L19 9l-4-4L4 16z", "M14 6l4 4"),
    PEN("M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z");
}

private val cache = HashMap<Pair<Ico, Float>, ImageVector>()

private fun vector(ico: Ico, stroke: Float): ImageVector = cache.getOrPut(ico to stroke) {
    val b = ImageVector.Builder(ico.name, 24.dp, 24.dp, 24f, 24f)
    ico.paths.forEach { d ->
        b.addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            stroke = SolidColor(Color.Black), strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        )
    }
    b.build()
}

@Composable
fun Icon(ico: Ico, color: Color, size: Dp = 20.dp, stroke: Float = 2f, modifier: Modifier = Modifier) {
    Image(
        painter = rememberVectorPainter(vector(ico, stroke)),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(size)
    )
}
