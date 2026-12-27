package com.docknd.sovran
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.ai.edge.litertlm.*
import com.llamatik.library.platform.LlamaBridge
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class LocalModel(val file:File){val name get()=file.name;val engine get()=if(name.endsWith(".gguf",true))"GGUF" else "LiteRT-LM";val sizeMb get()=file.length()/1048576}
object ModelStore{
 fun dir(ctx:Context)=File(ctx.filesDir,"models").apply{mkdirs()}
 fun list(ctx:Context)=dir(ctx).listFiles()?.filter{it.isFile&&(it.name.endsWith(".gguf",true)||it.name.endsWith(".litertlm",true))}?.sortedBy{it.name}?.map{LocalModel(it)}?:emptyList()
 fun selected(ctx:Context):LocalModel?{val n=ctx.getSharedPreferences("sovran",0).getString("model",null);return list(ctx).firstOrNull{it.name==n}?:list(ctx).firstOrNull()}
 fun select(ctx:Context,m:LocalModel){ctx.getSharedPreferences("sovran",0).edit().putString("model",m.name).apply()}
 fun delete(ctx:Context,m:LocalModel){m.file.delete()}
 private fun safeName(n:String)=n.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"),"_")
 fun validate(f:File){
  require(f.length()>1024){"File too small / corrupt"}
  if(f.name.endsWith(".gguf",true)){val h=ByteArray(4);f.inputStream().use{it.read(h)};require(String(h)=="GGUF"){"Not a GGUF file (bad magic)"}}
  else require(f.name.endsWith(".litertlm",true)){"Only .gguf or .litertlm"}
 }
 fun sha(f:File):String{val d=MessageDigest.getInstance("SHA-256");f.inputStream().use{val b=ByteArray(1 shl 20);while(true){val r=it.read(b);if(r<0)break;d.update(b,0,r)}};return d.digest().joinToString(""){"%02x".format(it)}}
 fun importUri(ctx:Context,uri:Uri,onProgress:(String)->Unit):LocalModel{
  var name="model.gguf";ctx.contentResolver.query(uri,null,null,null,null)?.use{c->if(c.moveToFirst()){val i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)c.getString(i)?.let{name=it}}}}
  name=safeName(name);require(name.endsWith(".gguf",true)||name.endsWith(".litertlm",true)){"Pick a .gguf or .litertlm file (got $name)"}
  val out=File(dir(ctx),name);val tmp=File(dir(ctx),"$name.part")
  val input=ctx.contentResolver.openInputStream(uri)?:error("Cannot open picked file")
  var copied=0L;input.use{inp->tmp.outputStream().use{o->val b=ByteArray(1 shl 20);while(true){val r=inp.read(b);if(r<0)break;o.write(b,0,r);copied+=r;if(copied%(64L*1048576)<1048576)onProgress("Importing ${copied/1048576} MB…")}}}
  try{validate(tmp)}catch(e:Throwable){tmp.delete();throw e}
  if(out.exists())out.delete();check(tmp.renameTo(out)){"Could not save imported model"}
  onProgress("Imported ${out.name} (${out.length()/1048576} MB) SHA-256 ${sha(out).take(16)}…")
  return LocalModel(out).also{select(ctx,it)}
 }
 // Hugging Face: direct resolve URL, blob URL, or owner/repo shorthand (smallest model file)
 fun resolveHf(input:String,token:String):Pair<String,String>{
  val s=input.trim()
  if(s.startsWith("http")){
   val u=s.replace("/blob/","/resolve/")
   require(u.contains(".gguf",true)||u.contains(".litertlm",true)){"Link must point to a .gguf or .litertlm file, or paste owner/repo"}
   return u to safeName(u.substringBefore('?'))
  }
  require(s.matches(Regex("[\\w.-]+/[\\w.-]+"))){"Paste a Hugging Face file link or owner/repo"}
  val api="https://huggingface.co/api/models/$s/tree/main?recursive=true"
  val c=URL(api).openConnection() as HttpURLConnection;if(token.isNotBlank())c.setRequestProperty("Authorization","Bearer $token")
  require(c.responseCode in 200..299){"Hugging Face lookup failed HTTP ${c.responseCode} (gated repo? add token)"}
  val arr=JSONArray(c.inputStream.bufferedReader().readText());var best:String?=null;var bestSize=Long.MAX_VALUE
  for(i in 0 until arr.length()){val o=arr.getJSONObject(i);val p=o.optString("path");if(p.endsWith(".gguf",true)||p.endsWith(".litertlm",true)){val sz=o.optLong("size",Long.MAX_VALUE);if(sz<bestSize){bestSize=sz;best=p}}}
  val p=best?:error("No .gguf/.litertlm file in $s")
  return "https://huggingface.co/$s/resolve/main/$p" to safeName(p)
 }
 fun download(ctx:Context,input:String,token:String,onProgress:(String)->Unit):LocalModel{
  val(url,name)=resolveHf(input,token);onProgress("Downloading $name…")
  var conn=URL(url).openConnection() as HttpURLConnection;conn.instanceFollowRedirects=true
  if(token.isNotBlank()&&url.contains("huggingface.co"))conn.setRequestProperty("Authorization","Bearer $token")
  require(conn.responseCode in 200..299){"Download failed HTTP ${conn.responseCode}"}
  val total=conn.contentLengthLong;val tmp=File(dir(ctx),"$name.part");var got=0L
  conn.inputStream.use{inp->tmp.outputStream().use{o->val b=ByteArray(1 shl 20);while(true){val r=inp.read(b);if(r<0)break;o.write(b,0,r);got+=r;if(got%(32L*1048576)<1048576)onProgress("Downloading ${got/1048576}${if(total>0)"/${total/1048576}" else ""} MB…")}}}
  try{validate(tmp)}catch(e:Throwable){tmp.delete();throw e}
  val out=File(dir(ctx),name);if(out.exists())out.delete();check(tmp.renameTo(out)){"Could not save download"}
  onProgress("Downloaded ${out.name} (${out.length()/1048576} MB) SHA-256 ${sha(out).take(16)}…")
  return LocalModel(out).also{select(ctx,it)}
 }
}
class LocalEngineProvider(private val ctx:Context):ModelProvider{
 override val name get()="On-device: "+(ModelStore.selected(ctx)?.let{"${it.engine} ${it.name}"}?:"no model imported")
 @Volatile private var ggufLoaded:String?=null
 override suspend fun chat(messages:List<ChatMessage>):String{
  val m=ModelStore.selected(ctx)?:return "No on-device model yet. Go to Models > Import model file, or paste a Hugging Face link. Nothing was sent online."
  val user=messages.lastOrNull{it.role=="user"}?.text?:"Hello"
  val history=messages.dropLast(1).takeLast(8).joinToString("\n"){"${it.role}: ${it.text}"}
  return if(m.engine=="GGUF"){
   if(ggufLoaded!=m.file.absolutePath){runCatching{LlamaBridge.shutdown()}
    val ok=runCatching{LlamaBridge.initGenerateModel(m.file.absolutePath)}.getOrDefault(false)
    require(ok){"GGUF load failed — file corrupt, unsupported, or out of RAM. Try a smaller model."};ggufLoaded=m.file.absolutePath}
   LlamaBridge.generateWithContext("You are Sovran, a helpful local-first assistant. Be concise.",history,user).ifBlank{"(empty reply from GGUF model)"}
  }else{
   Engine(EngineConfig(modelPath=m.file.absolutePath,backend=Backend.CPU(),cacheDir=ctx.cacheDir.absolutePath)).use{e->
    e.initialize();e.createConversation(ConversationConfig(systemInstruction=Contents.of("You are Sovran, a helpful local-first assistant. Be concise."))).use{c->
     c.sendMessage(if(history.isBlank())user else "$history\nuser: $user").toString().ifBlank{"(empty reply from LiteRT-LM model)"}}}}
 }
}
