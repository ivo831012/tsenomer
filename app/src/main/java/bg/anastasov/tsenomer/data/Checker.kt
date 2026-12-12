package bg.anastasov.tsenomer.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import bg.anastasov.tsenomer.MainActivity
import bg.anastasov.tsenomer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object Checker {
    private const val CHANNEL = "prices"
    private const val WORK = "price-check"

    fun schedule(ctx: Context) {
        val hours = Repo.settings.value.hours.toLong().coerceIn(1, 24)
        val req = PeriodicWorkRequestBuilder<CheckWorker>(hours, TimeUnit.HOURS, 20, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(hours, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** Checks one product, saves the result and returns a notification text if one is due. */
    suspend fun checkOne(ctx: Context, p: Product, notify: Boolean): Product = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val r = Fetch.product(ctx, p.url)
            if (p.thumb == 0L && r.image != null && Fetch.saveThumb(ctx, p.id, r.image)) {
                Repo.update(p.id) { it.copy(thumb = System.currentTimeMillis()) }
            }
            val old = p.price
            val changed = abs(r.price - old) >= 0.005
            Repo.update(p.id) { cur ->
                cur.copy(
                    history = if (changed) cur.history + PricePoint(now, r.price) else cur.history,
                    currency = r.currency.ifBlank { cur.currency },
                    lastChecked = now, error = null
                )
            }
            if (changed && notify) maybeNotify(ctx, p, old, r.price)
        } catch (e: Exception) {
            val msg = (e as? FetchError)?.message ?: "Неуспешна проверка"
            Repo.update(p.id) { it.copy(lastChecked = now, error = msg) }
        }
        Repo.products.value.firstOrNull { it.id == p.id } ?: p
    }

    suspend fun checkAll(ctx: Context, notify: Boolean) {
        for (p in Repo.products.value.toList()) checkOne(ctx, p, notify)
    }

    private fun maybeNotify(ctx: Context, p: Product, old: Double, new: Double) {
        val s = Repo.settings.value
        val pct = if (old > 0) (new - old) / old * 100 else 0.0
        val diff = Fmt.money(new - old, p.currency)
        val hitTarget = p.target != null && new <= p.target && old > p.target
        val title: String
        val body: String
        when {
            hitTarget -> {
                title = "🎯 Целевата цена е достигната"
                body = "${p.name} вече е ${Fmt.price(new, p.currency)} (цел: ${Fmt.price(p.target!!, p.currency)}) в ${p.store}."
            }
            new < old -> {
                if (!s.notifyDown || abs(pct) < s.minPercent) return
                title = "↓ Поевтиня с $diff (${Fmt.pct(pct)})"
                body = "${p.name} — сега ${Fmt.price(new, p.currency)} вместо ${Fmt.price(old, p.currency)} в ${p.store}."
            }
            else -> {
                if (!s.notifyUp || abs(pct) < s.minPercent) return
                title = "↑ Поскъпна с $diff (${Fmt.pct(pct)})"
                body = "${p.name} — сега ${Fmt.price(new, p.currency)} вместо ${Fmt.price(old, p.currency)} в ${p.store}."
            }
        }
        notify(ctx, p.id, title, body, down = new < old, thumb = Repo.thumbFile(p.id))
    }

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Промени в цените", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Когато следен продукт поевтинее или поскъпне"
        })
    }

    fun notify(ctx: Context, id: String, title: String, body: String, down: Boolean, thumb: java.io.File? = null) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createChannel(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = PendingIntent.getActivity(
            ctx, id.hashCode(),
            Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_PRODUCT, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = android.app.Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(android.app.Notification.BigTextStyle().bigText(body))
            .setColor(if (down) 0xFF0F4C4A.toInt() else 0xFFE2703A.toInt())
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply { thumb?.takeIf { it.exists() }?.let { f -> android.graphics.BitmapFactory.decodeFile(f.path)?.let { setLargeIcon(it) } } }
            .build()
        nm.notify(id.hashCode(), n)
    }
}

class CheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Repo.init(applicationContext)
        Repo.reload()
        Checker.checkAll(applicationContext, notify = true)
        return Result.success()
    }
}
