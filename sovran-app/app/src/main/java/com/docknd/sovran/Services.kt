package com.docknd.sovran
import android.accessibilityservice.AccessibilityService
import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import androidx.core.app.NotificationCompat
class SovranService:Service(){
 override fun onBind(i:Intent?):IBinder?=null
 override fun onStartCommand(i:Intent?,f:Int,id:Int):Int{
  val ch="sovran";getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(ch,"Sovran",NotificationManager.IMPORTANCE_LOW))
  val pi=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
  val n=NotificationCompat.Builder(this,ch).setContentTitle("Sovran is present").setContentText("Tap to open. STOP in app.").setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(pi).build()
  startForeground(1,n);return START_STICKY
 }
}
class CapsuleService:Service(){
 private var wm:WindowManager?=null;private var view:View?=null
 override fun onBind(i:Intent?):IBinder?=null
 override fun onStartCommand(i:Intent?,f:Int,id:Int):Int{
  if(view!=null)return START_STICKY
  if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}
  wm=getSystemService(WindowManager::class.java)
  val b=Button(this).apply{text="◉ Sovran";setOnClickListener{startActivity(Intent(this@CapsuleService,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))};setOnLongClickListener{stopSelf();true}}
  val p=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.END;x=16;y=180}
  view=b;wm?.addView(b,p);return START_STICKY
 }
 override fun onDestroy(){view?.let{runCatching{wm?.removeView(it)}};view=null;super.onDestroy()}
}
object ScreenState{ @Volatile var text="Accessibility not enabled yet"; @Volatile var pkg="" }
class SovranAccessibilityService:AccessibilityService(){
 override fun onServiceConnected(){ScreenState.text="Accessibility connected. Open another app, then return to Sovran > Control > Read screen."}
 override fun onAccessibilityEvent(e:AccessibilityEvent?){
  val root=rootInActiveWindow?:return;ScreenState.pkg=root.packageName?.toString()?:""
  if(SafetyGate.check(ScreenState.pkg)==Gate.REFUSE){ScreenState.text="Refused: sensitive app (${ScreenState.pkg}) — Sovran will not read or control it.";return}
  val sb=StringBuilder()
  fun walk(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int){if(n==null||d>12||sb.length>4000)return;n.text?.let{sb.append(it).append('\n')};n.contentDescription?.let{sb.append(it).append('\n')};for(i in 0 until n.childCount)walk(n.getChild(i),d+1)}
  walk(root,0);ScreenState.text=scrub(sb.toString()).ifBlank{"(screen has no readable text)"}
 }
 override fun onInterrupt(){}
}
fun scrub(s:String)=s.replace(Regex("\\b\\d{12,19}\\b"),"[card hidden]").replace(Regex("(?i)(password|otp|code)[: ]+\\S+"),"$1 [hidden]")
