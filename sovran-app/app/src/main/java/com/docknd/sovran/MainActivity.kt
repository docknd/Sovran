package com.docknd.sovran
import android.Manifest
import android.app.ActivityManager
import android.content.*
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.*
import android.provider.AlarmClock
import android.provider.Settings
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.*

class MainActivity:ComponentActivity(){
 override fun onCreate(b:Bundle?){super.onCreate(b);setContent{SovranApp()}}
}
@Composable fun SovranApp(){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val voice=remember{VoiceEngine(ctx)}
 var tab by remember{mutableStateOf("Chat")};var input by remember{mutableStateOf("")}
 var status by remember{mutableStateOf("Sovran v0.2.1 — device proof pending")}
 var providerKind by remember{mutableStateOf("On-device")}
 val messages=remember{mutableStateListOf(ChatMessage("assistant","Sovran v0.2. Import a GGUF/LiteRT model in Models, or use Ollama/cloud. Press 🎙 to talk."))}
 var models by remember{mutableStateOf(ModelStore.list(ctx))}
 var modelStatus by remember{mutableStateOf("Selected: "+(ModelStore.selected(ctx)?.name?:"none"))}
 var hf by remember{mutableStateOf("")};var hfToken by remember{mutableStateOf(Vault.get(ctx,"hfToken"))}
 var cloudKey by remember{mutableStateOf(Vault.migrate(ctx,"cloudKey","cloudKey"))}
 var ollamaUrl by remember{mutableStateOf("http://127.0.0.1:11434")}
 var memory by remember{mutableStateOf<List<MemoryItem>>(emptyList())}
 var audit by remember{mutableStateOf<List<AuditItem>>(emptyList())}
 var memInput by remember{mutableStateOf("")}
 var pendingApproval by remember{mutableStateOf<String?>(null)}
 fun refresh(){models=ModelStore.list(ctx);modelStatus="Selected: "+(ModelStore.selected(ctx)?.name?:"none")}
 fun send(qRaw:String){
  val q=qRaw.trim();if(q.isEmpty())return
  when(SafetyGate.check(q)){
   Gate.REFUSE->{messages.add(ChatMessage("assistant","Refused: that involves banking/payment/password/OTP. Sovran will not do that."));scope.launch{Audit.log(ctx,q,"REFUSE")};return}
   Gate.APPROVE->{pendingApproval=q;return}
   Gate.ALLOW->{}
  }
  // instant commands, no model
  val low=q.lowercase()
  val instant=when{
   low.contains("time")&&low.length<30->"Time: "+SimpleDateFormat("HH:mm, EEEE d MMMM",Locale.UK).format(Date())
   low.contains("battery")->"Battery: "+(ctx.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?:"?")+"%"
   low.startsWith("remember ")->{val t=q.drop(9);scope.launch{SovranDb.create(ctx).memory().insert(MemoryItem(text=t))};"Saved to memory: $t"}
   low.contains("torch on")||low.contains("flashlight on")->{runCatching{val cm=ctx.getSystemService(CameraManager::class.java);cm.setTorchMode(cm.cameraIdList[0],true)};"Torch on"}
   low.contains("torch off")||low.contains("flashlight off")->{runCatching{val cm=ctx.getSystemService(CameraManager::class.java);cm.setTorchMode(cm.cameraIdList[0],false)};"Torch off"}
   low.startsWith("timer ")->{val mins=low.filter{it.isDigit()}.toIntOrNull()?:1;runCatching{ctx.startActivity(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,mins*60).putExtra(AlarmClock.EXTRA_SKIP_UI,false))};"Timer $mins min — confirm in Clock app"}
   else->null}
  messages.add(ChatMessage("user",q));input=""
  if(instant!=null){messages.add(ChatMessage("assistant",instant));voice.speak(instant);return}
  status="Thinking…"
  scope.launch{val provider:ModelProvider=when(providerKind){"Ollama"->OllamaProvider(ollamaUrl);"Cloud"->CloudProvider(apiKey=cloudKey);else->LocalEngineProvider(ctx)}
   val r=withContext(Dispatchers.IO){runCatching{provider.chat(messages.toList())}.getOrElse{"Error: ${it.message}"}}
   messages.add(ChatMessage("assistant",r));status="Ready • ${provider.name}";Audit.log(ctx,q.take(120),"ALLOW")}
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->
  if(uri==null)modelStatus="Import cancelled" else scope.launch{modelStatus="Importing…"
   runCatching{withContext(Dispatchers.IO){ModelStore.importUri(ctx,uri){s->scope.launch{modelStatus=s}}}}.onSuccess{refresh();modelStatus="Imported & selected: ${it.name} (${it.sizeMb} MB). Chat tab > Send to test."}.onFailure{modelStatus="Import failed: ${it.message}"}}}
 val micPerm=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
  if(granted)voice.listen({status=it},{status="Heard: $it";send(it)},{status=it}) else status="Microphone permission denied — allow in Android Settings > Apps > Sovran > Permissions"}
 fun pressSpeak(){
  if(ContextCompat.checkSelfPermission(ctx,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)
   voice.listen({status=it},{status="Heard: $it";send(it)},{status=it})
  else micPerm.launch(Manifest.permission.RECORD_AUDIO)}
 MaterialTheme{Surface(Modifier.fillMaxSize()){Column(Modifier.fillMaxSize().padding(14.dp)){
  Text("◉ Sovran",style=MaterialTheme.typography.headlineLarge)
  Text(status,style=MaterialTheme.typography.bodySmall)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
   listOf("Chat","Models","Browser","Memory","Control","Status").forEach{t->Button(onClick={tab=t;if(t=="Memory")scope.launch{memory=SovranDb.create(ctx).memory().all();audit=SovranDb.create(ctx).audit().all()}},Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text(t,style=MaterialTheme.typography.labelSmall)}}}
  Spacer(Modifier.height(8.dp))
  when(tab){
  "Chat"->{
   LazyColumn(Modifier.weight(1f)){items(messages){Text("${it.role}: ${it.text}",Modifier.padding(vertical=4.dp))}}
   OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),label={Text("Ask Sovran")})
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
    Button(onClick={send(input)}){Text("Send")}
    Button(onClick={pressSpeak()}){Text("🎙 Speak")}
    Button(onClick={voice.stop();voice.stopSpeak();status="STOPPED"}){Text("STOP")}
    Button(onClick={ if(voice.wakeOn){voice.stopWake();status="Wake off"} else {voice.startWake({pressSpeak()},{status=it})} }){ Text("Hey Sovran / Wake off") } }
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("On-device","Ollama","Cloud").forEach{k->Button(onClick={providerKind=k;status="Provider: $k"}){Text(k)}}}
   Text("Try: 'time', 'battery', 'remember buy milk', 'timer 5', or ask your model.",style=MaterialTheme.typography.bodySmall)
  }
  "Models"->LazyColumn(Modifier.weight(1f)){
   item{Text("AI and keys > Models",style=MaterialTheme.typography.titleLarge)
   Text("1. GGUF (llama.cpp)  2. LiteRT-LM (.litertlm)  3. Hugging Face paste-link")
   Text(modelStatus)
   Button(onClick={picker.launch(arrayOf("*/*"))}){Text("Import model file (.gguf / .litertlm)")}
   Spacer(Modifier.height(8.dp))
   OutlinedTextField(hf,{hf=it},Modifier.fillMaxWidth(),label={Text("Hugging Face link or owner/repo")})
   OutlinedTextField(hfToken,{hfToken=it;Vault.put(ctx,"hfToken",it)},Modifier.fillMaxWidth(),label={Text("HF token (Keystore-encrypted, only if gated)")},visualTransformation=PasswordVisualTransformation())
   Button(onClick={scope.launch{modelStatus="Resolving Hugging Face…";runCatching{withContext(Dispatchers.IO){ModelStore.download(ctx,hf,hfToken){s->scope.launch{modelStatus=s}}}}.onSuccess{refresh();modelStatus="Downloaded & selected: ${it.name}. Chat > Send to test."}.onFailure{modelStatus="HF failed: ${it.message}"}}}){Text("Download & use")}
   Spacer(Modifier.height(8.dp));Text("Installed models (tap Use):")}
   items(models){m->Row{Text("${m.engine} • ${m.name} • ${m.sizeMb} MB",Modifier.weight(1f))
    Button(onClick={ModelStore.select(ctx,m);refresh()}){Text("Use")}
    Button(onClick={ModelStore.delete(ctx,m);refresh()}){Text("Delete")}}}
   item{Spacer(Modifier.height(8.dp));Text("Cloud / Ollama keys")
   OutlinedTextField(cloudKey,{cloudKey=it;Vault.put(ctx,"cloudKey",it)},Modifier.fillMaxWidth(),label={Text("Cloud API key (Keystore-encrypted)")},visualTransformation=PasswordVisualTransformation())
   OutlinedTextField(ollamaUrl,{ollamaUrl=it},Modifier.fillMaxWidth(),label={Text("Ollama URL")})
   Text("Small tiers: 0.5B default for ordinary phones, 1.5B balanced, large only 8 GB+ RAM with warning. No model bundled.",style=MaterialTheme.typography.bodySmall)}}
  "Browser"->BrowserTab{status=it}
  "Memory"->LazyColumn(Modifier.weight(1f)){
   item{Text("Memory (on-device only)",style=MaterialTheme.typography.titleLarge)
   OutlinedTextField(memInput,{memInput=it},Modifier.fillMaxWidth(),label={Text("Remember this")})
   Button(onClick={scope.launch{SovranDb.create(ctx).memory().insert(MemoryItem(text=memInput));memInput="";memory=SovranDb.create(ctx).memory().all()}}){Text("Save memory")}}
   items(memory){m->Row{Text(m.text,Modifier.weight(1f));Button(onClick={scope.launch{SovranDb.create(ctx).memory().delete(m.id);memory=SovranDb.create(ctx).memory().all()}}){Text("Delete")}}}
   item{Text("Audit log",style=MaterialTheme.typography.titleLarge)}
   items(audit){a->Text("${a.decision} • ${a.action}",style=MaterialTheme.typography.bodySmall)}}
  "Control"->LazyColumn(Modifier.weight(1f)){item{
   Text("Presence & app control",style=MaterialTheme.typography.titleLarge)
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
    Button(onClick={ctx.startForegroundService(Intent(ctx,SovranService::class.java));status="Presence started — check notification"}){Text("Start presence")}
    Button(onClick={ctx.stopService(Intent(ctx,SovranService::class.java));status="Presence stopped"}){Text("Stop")}}
   Button(onClick={if(Settings.canDrawOverlays(ctx)){ctx.startService(Intent(ctx,CapsuleService::class.java));status="Capsule overlay on — long-press it to remove"}else{ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:${ctx.packageName}")));status="Allow 'display over other apps', then tap Capsule again"}}){Text("Capsule overlay")}
   Button(onClick={ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));status="Enable Sovran app control in Accessibility, then return"}){Text("Enable app control (Accessibility)")}
   var screen by remember{mutableStateOf(ScreenState.text)}
   Button(onClick={screen="App: ${ScreenState.pkg}\n${ScreenState.text}"}){Text("Read screen (scrubbed)")}
   Text(screen)
   Spacer(Modifier.height(8.dp));Text("Wireless ADB / AppFunctions: scaffolding only in v0.2 — not claimed working.")
   var adb by remember{mutableStateOf("Not checked")}
   Button(onClick={scope.launch{adb=withContext(Dispatchers.IO){runCatching{Socket("127.0.0.1",5555).use{"ADB port 5555 reachable (pairing/AppFunctions not yet implemented)"}}.getOrElse{"ADB loopback not reachable: ${it.message}. Enable Wireless debugging to test."}}}}){Text("Check ADB loopback")}
   Text(adb)
   Spacer(Modifier.height(8.dp));Text("Calls: prepare-only. Sandbox (Linux/PRoot): grey, not in v0.2 — GPL/size decision pending.")
   Button(onClick={pendingApproval="call (dialler will open, you press call)"}){Text("Prepare a call…")}}}
  else->LazyColumn(Modifier.weight(1f)){item{
   Text("Status / self-test v0.2.1",style=MaterialTheme.typography.titleLarge)
   Text("🟢 CI/source: GGUF+LiteRT engines wired, import copy/validate/SHA, HF download, press-speak single mic owner, UK TTS, visible browser, memory+audit, capsule overlay, accessibility read (scrubbed), safety gates, instant commands")
   Text("🟡 Yellow: wake is experimental recogniser-based (not true keyword spotter); app-control tap/type not yet; ADB scaffolding only; cloud/HF keys Keystore-encrypted")
   Text("⚪ Grey: calls answering, Linux sandbox, Persona Vault, true sherpa KWS, AppFunctions execution")
   Text("Tap test: 1 Models>Import .gguf 2 Chat>Send 'hello' 3 🎙 Speak 4 Browser>open site 5 Control>Capsule 6 Memory>save")
   Text("RAM: ${(ctx.getSystemService(ActivityManager::class.java)?.let{val mi=ActivityManager.MemoryInfo();it.getMemoryInfo(mi);mi.totalMem/1048576}?:0)} MB total")
  }}}
 }}}
 pendingApproval?.let{q->AlertDialog(onDismissRequest={pendingApproval=null},title={Text("Approve?")},text={Text("Sovran will: $q\nSend/buy/post/delete/call always need your approval.")},
  confirmButton={Button(onClick={pendingApproval=null;scope.launch{Audit.log(ctx,q,"APPROVED")}
   if(q.startsWith("call"))ctx.startActivity(Intent(Intent.ACTION_DIAL))
   else{messages.add(ChatMessage("user",q));messages.add(ChatMessage("assistant","Approved and logged. Executing gated actions in other apps is yellow in v0.2 — Sovran prepared it, you complete the final tap."))}}){Text("Approve")}},
  dismissButton={Button(onClick={pendingApproval=null;scope.launch{Audit.log(ctx,q,"DENIED")}}){Text("Cancel")}}) }
}
@Composable fun BrowserTab(onStatus:(String)->Unit){
 var url by remember{mutableStateOf("https://example.com")};var pageText by remember{mutableStateOf("")};var takeover by remember{mutableStateOf(false)}
 val webRef=remember{mutableStateOf<WebView?>(null)}
 Column(Modifier.fillMaxSize()){
  Row{OutlinedTextField(url,{url=it},Modifier.weight(1f),label={Text("Address")})
   Button(onClick={val u=if(url.startsWith("http"))url else "https://$url"
    if(SafetyGate.checkUrl(u)==Gate.REFUSE)onStatus("Refused: banking/payment/password site") else webRef.value?.loadUrl(u)}){Text("Go")}}
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
   Button(onClick={webRef.value?.goBack()}){Text("Back")}
   Button(onClick={webRef.value?.reload()}){Text("Reload")}
   Button(onClick={takeover=!takeover;onStatus(if(takeover)"You have control (takeover)" else "Sovran browsing")}){Text(if(takeover)"Give back" else "Take over")}
   Button(onClick={webRef.value?.evaluateJavascript("(function(){return document.title+'\\n'+document.body.innerText.slice(0,3000)})()"){v->pageText=scrub(v?.trim('"')?.replace("\\n","\n")?:"")};onStatus("Page read (scrubbed)")}){Text("Read page")}}
  AndroidView(factory={c->WebView(c).apply{settings.javaScriptEnabled=true;webViewClient=WebViewClient();loadUrl(url);webRef.value=this}},Modifier.weight(1f).fillMaxWidth())
  if(pageText.isNotBlank())Text(pageText.take(1200),style=MaterialTheme.typography.bodySmall)
 }
}
