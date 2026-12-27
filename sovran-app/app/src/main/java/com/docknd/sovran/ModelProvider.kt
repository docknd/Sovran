package com.docknd.sovran
import java.net.HttpURLConnection; import java.net.URL
data class ChatMessage(val role:String,val text:String)
interface ModelProvider { val name:String; suspend fun chat(messages:List<ChatMessage>):String }
class OllamaProvider(private val baseUrl:String="http://127.0.0.1:11434",private val model:String="qwen2.5:0.5b"):ModelProvider{
 override val name="Ollama (local/LAN)"
 override suspend fun chat(messages:List<ChatMessage>):String=postJson("$baseUrl/api/chat",chatJson(model,messages,false))
}
class CloudProvider(private val baseUrl:String="https://api.openai.com/v1",private val model:String="gpt-4o-mini",private val apiKey:String=""):ModelProvider{
 override val name="Cloud (OpenAI-compatible)"
 override suspend fun chat(messages:List<ChatMessage>):String{
  if(apiKey.isBlank()) return "No cloud API key set yet. Add one in a later sprint — nothing was sent."
  return postJson("$baseUrl/chat/completions",chatJson(model,messages,true),apiKey)
 }
}
class LocalPlaceholderProvider:ModelProvider{
 override val name="On-device GGUF / LiteRT-LM (placeholder)"
 override suspend fun chat(messages:List<ChatMessage>)="On-device engine not bundled in Sprint 1. GGUF, LiteRT-LM, Hugging Face download and file import are labelled placeholders — no fake inference."
}
fun esc(s:String)=s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")
fun chatJson(model:String,messages:List<ChatMessage>,cloud:Boolean):String{
 val msgs=messages.joinToString(","){"{\"role\":\"${it.role}\",\"content\":\"${esc(it.text)}\"}"}
 return if(cloud) "{\"model\":\"${esc(model)}\",\"messages\":[$msgs]}" else "{\"model\":\"${esc(model)}\",\"stream\":false,\"messages\":[$msgs]}"
}
fun postJson(url:String,body:String,key:String=""):String{
 val c=URL(url).openConnection() as HttpURLConnection
 c.requestMethod="POST"; c.connectTimeout=8000; c.readTimeout=30000; c.doOutput=true
 c.setRequestProperty("Content-Type","application/json")
 if(key.isNotBlank()) c.setRequestProperty("Authorization","Bearer $key")
 c.outputStream.use{it.write(body.toByteArray())}
 val stream=if(c.responseCode in 200..299)c.inputStream else c.errorStream
 return stream.bufferedReader().readText().take(4000)
}
