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
data class ScreenElement(val id:Int,val label:String,val clickable:Boolean,val editable:Boolean,val password:Boolean,val identity:String)
object ScreenState{
 @Volatile var text="Accessibility not enabled yet"; @Volatile var pkg=""
 @Volatile var elements:List<ScreenElement> = emptyList()
 @Volatile var service:SovranAccessibilityService?=null
 @Volatile var updatedAt:Long=0
 @Volatile var windowId:Int=-1
 @Volatile var hasPassword:Boolean=false
 fun clear(msg:String){text=msg;elements=emptyList();hasPassword=false;windowId=-1;updatedAt=System.currentTimeMillis()}
}
class SovranAccessibilityService:AccessibilityService(){
 override fun onServiceConnected(){ScreenState.service=this;ScreenState.text="Accessibility connected. Open another app, then return to Sovran > Control > Read screen."}
 override fun onDestroy(){if(ScreenState.service===this)ScreenState.service=null;super.onDestroy()}
 private fun labelOf(n:android.view.accessibility.AccessibilityNodeInfo):String=
  if(n.isPassword)"[password field]" else scrub((n.text?:n.contentDescription?:"").toString().trim()).take(80)
 private fun identityOf(n:android.view.accessibility.AccessibilityNodeInfo):String{
  val r=android.graphics.Rect();n.getBoundsInScreen(r)
  return listOf(n.className?.toString()?:"",n.viewIdResourceName?:"",r.toShortString(),
   n.isClickable.toString(),n.isEditable.toString(),n.isPassword.toString()).joinToString("|")
 }
 private fun collect(root:android.view.accessibility.AccessibilityNodeInfo):List<android.view.accessibility.AccessibilityNodeInfo>{
  val out=mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
  fun walk(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int){
   if(n==null||d>12||out.size>=80)return
   val raw=(n.text?:n.contentDescription?:"").toString().trim()
   if((n.isClickable||n.isEditable)&&(raw.isNotBlank()||n.isPassword))out.add(n)
   for(i in 0 until n.childCount)walk(n.getChild(i),d+1)}
  walk(root,0);return out
 }
 private fun screenHasPassword(root:android.view.accessibility.AccessibilityNodeInfo):Boolean{
  var found=false
  fun walk(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int){
   if(n==null||d>12||found)return
   if(n.isPassword){found=true;return}
   for(i in 0 until n.childCount)walk(n.getChild(i),d+1)}
  walk(root,0);return found
 }
 /** Revalidate snapshot freshness, active package/window, sensitive-app
  *  policy, password presence and element identity immediately pre-action. */
 /** Locate the exact snapshot window among interactive windows. Refuse
  *  (null) if it is gone or ambiguous — never guess another window. */
 private fun targetRoot(expectedPkg:String,expectedWindowId:Int):android.view.accessibility.AccessibilityNodeInfo?{
  val candidates=mutableListOf<android.view.accessibility.AccessibilityNodeInfo>()
  runCatching{windows}.getOrNull()?.forEach{w->w.root?.let{r->
   if((r.packageName?.toString()?:"")==expectedPkg&&r.windowId==expectedWindowId)candidates.add(r)}}
  rootInActiveWindow?.let{r->
   if((r.packageName?.toString()?:"")==expectedPkg&&r.windowId==expectedWindowId&&
      candidates.none{it.windowId==r.windowId})candidates.add(r)}
  return if(candidates.size==1)candidates[0] else null
 }
 private fun validate(root:android.view.accessibility.AccessibilityNodeInfo?,
                      node:android.view.accessibility.AccessibilityNodeInfo?=null,
                      expectedLabel:String?=null,expectedIdentity:String?=null):String?{
  if(root==null)return "Refused: no active window — nothing done"
  return ControlPolicy.validate(
   snapshotPkg=ScreenState.pkg,activePkg=root.packageName?.toString()?:"",
   snapshotWindowId=ScreenState.windowId,activeWindowId=root.windowId,
   updatedAt=ScreenState.updatedAt,now=System.currentTimeMillis(),
   screenHasPassword=screenHasPassword(root),targetIsPassword=node?.isPassword?:false,
   expectedLabel=expectedLabel,actualLabel=node?.let{labelOf(it)},
   expectedIdentity=expectedIdentity,actualIdentity=node?.let{identityOf(it)})
 }
 /** Gated tap: caller approval first; service independently refuses
  *  password nodes, sensitive/uncertain apps and changed screens. */
 fun tapElement(id:Int,expectedLabel:String,expectedIdentity:String):String{
  val root=targetRoot(ScreenState.pkg,ScreenState.windowId)?:return "Refused: target window gone or ambiguous — nothing tapped. Read screen again"
  val node=collect(root).getOrNull(id)?:return "Element gone — refresh the screen list"
  validate(root,node,expectedLabel,expectedIdentity)?.let{return it}
  val label=labelOf(node)
  if(SafetyGate.check(label)==Gate.REFUSE)return "Refused: sensitive control"
  if(!node.isClickable)return "Refused: element is not clickable"
  return if(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))"Tapped: $label" else "Tap failed — element may not be clickable"
 }
 /** Gated type: never into/near password fields, never sensitive apps. */
 fun typeInto(id:Int,text:String,expectedLabel:String,expectedIdentity:String):String{
  val root=targetRoot(ScreenState.pkg,ScreenState.windowId)?:return "Refused: target window gone or ambiguous — nothing typed. Read screen again"
  val node=collect(root).getOrNull(id)?:return "Field gone — refresh the screen list"
  validate(root,node,expectedLabel,expectedIdentity)?.let{return it}
  if(!node.isEditable)return "Refused: field is not editable"
  val args=android.os.Bundle().apply{putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text)}
  return if(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,args))"Typed ${text.length} chars" else "Type failed — field may not be editable"
 }
 fun scroll(forward:Boolean,expectedPkg:String,expectedWindowId:Int):String{
  val root=targetRoot(expectedPkg,expectedWindowId)?:return "Refused: target window gone or ambiguous — nothing scrolled. Read screen again"
  // Scroll gets the same freshness/package/window/password checks as tap/type.
  ControlPolicy.validate(snapshotPkg=expectedPkg,activePkg=root.packageName?.toString()?:"",
   snapshotWindowId=expectedWindowId,activeWindowId=root.windowId,
   updatedAt=ScreenState.updatedAt,now=System.currentTimeMillis(),
   screenHasPassword=screenHasPassword(root))?.let{return it}
  val action=if(forward)android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
  fun tryScroll(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int):Boolean{
   if(n==null||d>12)return false
   if(n.isScrollable&&n.performAction(action))return true
   for(i in 0 until n.childCount)if(tryScroll(n.getChild(i),d+1))return true
   return false}
  return if(tryScroll(root,0))"Scrolled" else "Nothing scrollable found"
 }
 override fun onAccessibilityEvent(e:AccessibilityEvent?){
  val root=rootInActiveWindow?:return
  val pkg=root.packageName?.toString()?:""
  if(pkg==packageName)return // keep target snapshot while approving in Sovran; it ages and expires
  ScreenState.pkg=pkg;ScreenState.windowId=root.windowId
  ScreenState.hasPassword=screenHasPassword(root)
  if(SensitiveAppPolicy.checkPackage(pkg)==Gate.REFUSE){
   ScreenState.clear("Refused: sensitive or uncertain app ($pkg) — Sovran will not read or control it.")
   ScreenState.pkg=pkg;return}
  val sb=StringBuilder()
  fun walk(n:android.view.accessibility.AccessibilityNodeInfo?,d:Int){if(n==null||d>12)return
   val label=(n.text?:n.contentDescription?:"").toString().trim()
   if(label.isNotBlank()&&sb.length<=4000)sb.append(if(n.isPassword)"[password field]" else label).append('\n')
   for(i in 0 until n.childCount)walk(n.getChild(i),d+1)}
  walk(root,0)
  ScreenState.elements=collect(root).mapIndexed{i,n->
   ScreenElement(i,labelOf(n),n.isClickable,n.isEditable,n.isPassword,identityOf(n))}
  ScreenState.updatedAt=System.currentTimeMillis()
  ScreenState.text=scrub(sb.toString()).ifBlank{"(screen has no readable text)"}
 }
 override fun onInterrupt(){}
 override fun onUnbind(intent:Intent?):Boolean{if(ScreenState.service===this)ScreenState.service=null;ScreenState.clear("Accessibility disconnected");return super.onUnbind(intent)}
}
fun scrub(s:String)=s.replace(Regex("\\b\\d{12,19}\\b"),"[card hidden]").replace(Regex("(?i)(password|otp|code)[: ]+\\S+"),"$1 [hidden]")
