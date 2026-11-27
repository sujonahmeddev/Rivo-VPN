package app.rivo.vpn

import android.app.Application
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.dnstt.DnsttRuntime

class RivoApplication : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        DnsttRuntime.attach(this)
        DnsttRuntime.logBinaryState()
        graph = AppGraph(this)
        app.rivo.vpn.service.AutoConnectManager.start(this, graph)
        AppLog.info("App", "Rivo VPN starting (pid ${android.os.Process.myPid()})")
    }
}
