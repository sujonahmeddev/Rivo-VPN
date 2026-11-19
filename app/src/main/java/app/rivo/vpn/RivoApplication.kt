package app.rivo.vpn

import android.app.Application
import app.rivo.vpn.data.repository.AppLog

class RivoApplication : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        AppLog.info("App", "RIVO VPN starting (pid ${android.os.Process.myPid()})")
    }
}
