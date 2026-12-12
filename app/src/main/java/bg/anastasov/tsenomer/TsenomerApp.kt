package bg.anastasov.tsenomer

import android.app.Application
import bg.anastasov.tsenomer.data.Checker
import bg.anastasov.tsenomer.data.Repo

class TsenomerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Checker.createChannel(this)
    }
}
