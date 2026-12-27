package com.docknd.sovran
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
data class ChatMessage(val role:String,val text:String)
interface ModelProvider{val name:String;suspend fun chat(messages:List<ChatMessage>):String}
fun esc(s:String)=s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")
fun chatJson(model:String,messages:List<ChatMessage>):String{
 val msgs=messages.joinToString(","){"{\"role\":\"${it.role}\",\"content\":\"${esc(it.text)}\"}"}
 return "{\"model\":\"${esc(model)}\",\"stream\":false,\"messages\":[$msgs]}"
}
fun postJson(url:String,body:String,key:String=""):String{
 val c=URL(url).openConnection() as HttpURLConnection;c.requestMethod="POST";c.connectTimeout=8000;c.readTimeout=60000;c.doOutput=true
 c.setRequestProperty("Content-Type","application/json");if(key.isNotBlank())c.setRequestProperty("Authorization","Bearer $key")
 c.outputStream.use{it.write(body.toByteArray())}
 val txt=(if(c.responseCode in 200..299)c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
 require(c.responseCode in 200..299){"HTTP ${c.responseCode}: ${txt.take(300)}"}
 val o=JSONObject(txt)
 o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf{it.isNotBlank()}?.let{return it}
 o.optJSONObject("message")?.optString("content")?.takeIf{it.isNotBlank()}?.let{return it}
 return txt.take(4000)
}
class OllamaProvider(private val baseUrl:String="http://127.0.0.1:11434",private val model:String="qwen2.5:0.5b"):ModelProvider{
 override val name="Ollama $baseUrl ($model)"
 override suspend fun chat(messages:List<ChatMessage>)=postJson("$baseUrl/api/chat",chatJson(model,messages))
}
class CloudProvider(private val baseUrl:String="https://api.openai.com/v1",private val model:String="gpt-4o-mini",private val apiKey:String=""):ModelProvider{
 override val name="Cloud (OpenAI-compatible)"
 override suspend fun chat(messages:List<ChatMessage>):String{
  if(apiKey.isBlank())return "No cloud API key set. Models tab > paste key. Nothing was sent."
  return postJson("$baseUrl/chat/completions",chatJson(model,messages),apiKey)
 }
}
