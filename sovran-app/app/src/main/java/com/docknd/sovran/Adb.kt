package com.docknd.sovran
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.*
import java.net.Socket

/** Wireless ADB discovery (honest scope): finds _adb-tls-connect services on the LAN
 *  via mDNS and checks loopback. Pairing + AppFunctions execution over ADB are NOT
 *  implemented yet — EXECUTE_APP_FUNCTIONS is system-only, so that path needs a paired
 *  ADB session; this screen proves discovery and guides setup, nothing more. */
object AdbDiscovery{
 suspend fun discover(ctx:Context,timeoutMs:Long=6000):List<String> = withContext(Dispatchers.Main){
  val found=mutableListOf<String>()
  val nsd=ctx.getSystemService(NsdManager::class.java)?:return@withContext listOf("mDNS unavailable on this device")
  val listener=object:NsdManager.DiscoveryListener{
   override fun onDiscoveryStarted(t:String){}
   override fun onServiceFound(s:NsdServiceInfo){
    nsd.resolveService(s,object:NsdManager.ResolveListener{
     override fun onResolveFailed(si:NsdServiceInfo,e:Int){}
     override fun onServiceResolved(si:NsdServiceInfo){
      val host=si.host?.hostAddress?:"?";val line="${si.serviceName} at $host:${si.port}"
      synchronized(found){if(line !in found)found.add(line)}
     }})}
   override fun onServiceLost(s:NsdServiceInfo){}
   override fun onDiscoveryStopped(t:String){}
   override fun onStartDiscoveryFailed(t:String,e:Int){}
   override fun onStopDiscoveryFailed(t:String,e:Int){}
  }
  runCatching{nsd.discoverServices("_adb-tls-connect._tcp",NsdManager.PROTOCOL_DNS_SD,listener)}
   .onFailure{return@withContext listOf("Discovery failed: ${it.message}")}
  delay(timeoutMs)
  runCatching{nsd.stopServiceDiscovery(listener)}
  synchronized(found){found.toList()}
 }
 suspend fun loopback():String=withContext(Dispatchers.IO){
  runCatching{Socket("127.0.0.1",5555).use{"Loopback ADB port 5555 reachable (pairing/AppFunctions execution not yet implemented)"}}
   .getOrElse{"Loopback ADB not reachable. Enable Developer options > Wireless debugging, then Discover."}
 }
}
