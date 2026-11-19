package app.rivo.vpn

import android.app.Application
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.xray.XrayRuntime
import app.rivo.vpn.engine.dnstt.DnsttRuntime

class RivoApplication : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        XrayRuntime.attach(this)
        DnsttRuntime.attach(this)
        DnsttRuntime.logBinaryState()
        graph = AppGraph(this)
        AppLog.info("App", "RIVO VPN starting (pid ${android.os.Process.myPid()})")
    }
}
