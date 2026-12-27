package com.docknd.sovran
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.*
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/** Wireless ADB discovery only: mDNS connect+pairing services, resolves queued
 *  one-at-a-time (parallel resolveService fails on many OEMs). Pairing and
 *  AppFunctions execution NOT implemented (EXECUTE_APP_FUNCTIONS is system-only). */
object AdbDiscovery{
 suspend fun discover(ctx:Context,timeoutMs:Long=6000):List<String> = withContext(Dispatchers.Main){
  val found=mutableSetOf<String>()
  val errors=mutableSetOf<String>()
  val nsd=ctx.getSystemService(NsdManager::class.java)
  if(nsd==null) return@withContext listOf("mDNS unavailable on this device")
  val queue=ConcurrentLinkedQueue<NsdServiceInfo>()
  val resolving=AtomicBoolean(false)
  fun pump(){
   if(!resolving.compareAndSet(false,true)) return
   val next=queue.poll()
   if(next==null){resolving.set(false);return}
   nsd.resolveService(next,object:NsdManager.ResolveListener{
    override fun onResolveFailed(si:NsdServiceInfo,e:Int){resolving.set(false);pump()}
    override fun onServiceResolved(si:NsdServiceInfo){
     val host=si.host?.hostAddress?:"?"
     val kind=if(si.serviceType.contains("pairing"))"pairing" else "connect"
     synchronized(found){found.add(si.serviceName+" ("+kind+") at "+host+":"+si.port)}
     resolving.set(false);pump()
    }
   })
  }
  val listeners=mutableListOf<NsdManager.DiscoveryListener>()
  for(type in listOf("_adb-tls-connect._tcp","_adb-tls-pairing._tcp")){
   val listener=object:NsdManager.DiscoveryListener{
    override fun onDiscoveryStarted(t:String){}
    override fun onServiceFound(s:NsdServiceInfo){queue.add(s);pump()}
    override fun onServiceLost(s:NsdServiceInfo){}
    override fun onDiscoveryStopped(t:String){}
    override fun onStartDiscoveryFailed(t:String,e:Int){synchronized(errors){errors.add("Discovery start failed ("+type+"): code "+e)}}
    override fun onStopDiscoveryFailed(t:String,e:Int){}
   }
   listeners.add(listener)
   runCatching{nsd.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,listener)}
    .onFailure{synchronized(errors){errors.add("Discovery failed ("+type+"): "+it.message)}}
  }
  delay(timeoutMs)
  for(l in listeners) runCatching{nsd.stopServiceDiscovery(l)}
  val a=synchronized(found){found.sorted()}
  val b=synchronized(errors){errors.sorted()}
  a+b
 }
 suspend fun loopback():String=withContext(Dispatchers.IO){
  runCatching{
   Socket().use{it.connect(InetSocketAddress("127.0.0.1",5555),1500)
    "Loopback ADB port 5555 reachable (pairing/AppFunctions execution not yet implemented)"}
  }.getOrElse{"Loopback ADB not reachable. Enable Developer options > Wireless debugging, then Discover."}
 }
}
