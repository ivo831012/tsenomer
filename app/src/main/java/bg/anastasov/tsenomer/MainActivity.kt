package bg.anastasov.tsenomer

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import bg.anastasov.tsenomer.data.Checker
import bg.anastasov.tsenomer.data.PriceFetcher
import bg.anastasov.tsenomer.data.Repo
import bg.anastasov.tsenomer.ui.App

/** Things that arrive from outside the app: a shared link or a tapped notification. */
object Incoming {
    var link by mutableStateOf<String?>(null)
    var productId by mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    companion object { const val EXTRA_PRODUCT = "product" }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        Repo.init(this)
        Checker.schedule(this)
        handle(intent)
        setContent {
            App(onDark = { dark ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        Repo.reload()
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        if (i.action == Intent.ACTION_SEND) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: return
            Incoming.link = PriceFetcher.extractUrl(text) ?: text.trim()
        }
        i.getStringExtra(EXTRA_PRODUCT)?.let { Incoming.productId = it }
    }
}
