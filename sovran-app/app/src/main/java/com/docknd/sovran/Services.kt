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
data class ScreenElement(val id:Int,val label:String,val clickable:Boolean,val editable:Boolean,val password:Boolean)
object ScreenState{
 @Volatile var text="Accessibility not enabled yet"; @Volatile var pkg=""
 @Volatile var elements:List<ScreenElement> = emptyList()
 @Volatile var service:SovranAccessibilityService?=null
 @Volatile var updatedAt:Long=0
 fun clear(msg:String){text=msg;elements=emptyList();updatedAt=System.currentTimeMillis()}
}
class SovranAccessibilityService:AccessibilityService(){
 override fun onServiceConnected(){ScreenState.service=this;ScreenState.text="Accessibility connected. Open another app, then return to Sovran > Control > Read screen."}
 override fun onDestroy(){if(ScreenState.service===this)ScreenState.service=null;super.onDestroy()}
 /** Gated tap: caller must have user approval first. Re-checks sensitive app + label here. */
 fun tapElement(id:Int,expectedLabel:String=""):String{
  if(System.currentTimeMillis()-ScreenState.updatedAt>30000)return "Screen snapshot is stale — Read screen again, then approve"
  if(SafetyGate.check(ScreenState.pkg)==Gate.REFUSE)return "Refused: sensitive app"
  val node=findById(rootInActiveWindow,id,0)?:return "Element gone — refresh the screen list"
  val label=(node.text?:node.contentDescription?:"").toString()
  if(expectedLabel.isNotBlank()&&scrub(label).take(80)!=expectedLabel)return "Screen changed since approval — nothing tapped. Read screen again"
  if(SafetyGate.check(label)==Gate.REFUSE)return "Refused: sensitive control"
  return if(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))"Tapped: ${label.ifBlank{"(unlabelled)"}}" else "Tap failed — element may not be clickable"
 }
 /** Gated type: never into password fields, never sensitive apps. Caller approves first. */
 fun typeInto(id:Int,text:String,expectedLabel:String=""):String{
  if(System.currentTimeMillis()-ScreenState.updatedAt>30000)return "Screen snapshot is stale — Read screen again, then approve"
  if(SafetyGate.check(ScreenState.pkg)==Gate.REFUSE)return "Refused: sensitive app"
  val node=findById(rootInActiveWindow,id,0)?:return "Field gone — refresh the screen list"
  if(node.isPassword)return "Refused: Sovran never types into password fields"
  val flabel=(node.text?:node.contentDescription?:"").toString()
  if(expectedLabel.isNotBlank()&&scrub(flabel).take(80)!=expectedLabel)return "Screen changed since approval — nothing typed. Read screen again"
  val args=android.os.Bundle().apply{putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text)}
  return if(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,args))"Typed ${text.length} chars" else "Type failed — field may not be editable"
 }
 fun scroll(forward:Boolean):String{
  if(SafetyGate.check(ScreenState.pkg)==Gate.REFUSE)return "Refused: sensitive app"
  val root=rootInActiveWindow?:return "No active window"
  val action=if(forward)android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
  fun tryScroll(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int):Boolean{
   if(n==null||d>12)return false
   if(n.isScrollable&&n.performAction(action))return true
   for(i in 0 until n.childCount)if(tryScroll(n.getChild(i),d+1))return true
   return false}
  return if(tryScroll(root,0))"Scrolled" else "Nothing scrollable found"
 }
 private fun findById(n:android.view.accessibility.AccessibilityNodeInfo?,id:Int,d:Int):android.view.accessibility.AccessibilityNodeInfo?{
  if(n==null||d>12)return null
  // ids are assigned in the same depth-first order as collect()
  var counter=0;var found:android.view.accessibility.AccessibilityNodeInfo?=null
  fun walk(x:android.view.accessibility.AccessibilityNodeInfo?,depth:Int){
   if(x==null||depth>12||found!=null)return
   val label=(x.text?:x.contentDescription?:"").toString().trim()
   if((x.isClickable||x.isEditable)&&label.isNotBlank()){if(counter==id){found=x;return};counter++}
   for(i in 0 until x.childCount)walk(x.getChild(i),depth+1)}
  walk(n,0);return found
 }
 override fun onAccessibilityEvent(e:AccessibilityEvent?){
  val root=rootInActiveWindow?:return;ScreenState.pkg=root.packageName?.toString()?:""
  if(SafetyGate.check(ScreenState.pkg)==Gate.REFUSE){ScreenState.clear("Refused: sensitive app (${ScreenState.pkg}) — Sovran will not read or control it.");return}
  val sb=StringBuilder();val els=mutableListOf<ScreenElement>()
  fun walk(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int){if(n==null||d>12)return
   val label=(n.text?:n.contentDescription?:"").toString().trim()
   if(label.isNotBlank()&&sb.length<=4000)sb.append(if(n.isPassword)"[password field]" else label).append('\n')
   if((n.isClickable||n.isEditable)&&label.isNotBlank()&&els.size<80)
    els.add(ScreenElement(els.size,scrub(label).take(80),n.isClickable,n.isEditable,n.isPassword))
   for(i in 0 until n.childCount)walk(n.getChild(i),d+1)}
  walk(root,0);ScreenState.elements=els;ScreenState.updatedAt=System.currentTimeMillis()
  ScreenState.text=scrub(sb.toString()).ifBlank{"(screen has no readable text)"}
 }
 override fun onInterrupt(){}
 override fun onUnbind(intent:Intent?):Boolean{if(ScreenState.service===this)ScreenState.service=null;ScreenState.clear("Accessibility disconnected");return super.onUnbind(intent)}
}
fun scrub(s:String)=s.replace(Regex("\\b\\d{12,19}\\b"),"[card hidden]").replace(Regex("(?i)(password|otp|code)[: ]+\\S+"),"$1 [hidden]")
