package com.docknd.sovran
import android.content.Intent; import android.net.Uri; import android.os.Bundle
import androidx.activity.ComponentActivity; import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent; import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*; import androidx.compose.foundation.lazy.LazyColumn; import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.Modifier; import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
class MainActivity:ComponentActivity(){
 override fun onCreate(b:Bundle?){ super.onCreate(b); setContent{ SovranApp(
  startService={ startForegroundService(Intent(this,SovranService::class.java)) },
  stopService={ stopService(Intent(this,SovranService::class.java)) }) } }
}
@Composable fun SovranApp(startService:()->Unit,stopService:()->Unit){
 var tab by remember{mutableStateOf("Chat")}
 var input by remember{mutableStateOf("")}
 var provider by remember{mutableStateOf<ModelProvider>(LocalPlaceholderProvider())}
 var imported by remember{mutableStateOf("No model file imported yet")}
 val messages=remember{mutableStateListOf(ChatMessage("assistant","Sovran Sprint 1. Capsule/chat skeleton. On-device inference is a labelled placeholder — no fake answers."))}
 val scope=rememberCoroutineScope()
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ uri:Uri?->
  imported=if(uri==null)"Import cancelled" else "Picked file: $uri (copy/validate/load = Sprint 2, not done yet)" }
 MaterialTheme{ Surface(Modifier.fillMaxSize()){
  Column(Modifier.fillMaxSize().padding(16.dp)){
   Text("Sovran",style=MaterialTheme.typography.headlineLarge)
   Text("Local-first agent • Sprint 1 • device proof pending")
   Row{ listOf("Chat","Models","Safety","Status").forEach{ Button(onClick={tab=it},Modifier.padding(end=6.dp)){Text(it)} } }
   Spacer(Modifier.height(12.dp))
   when(tab){
    "Chat"->{
     LazyColumn(Modifier.weight(1f)){ items(messages){ Text("${it.role}: ${it.text}",Modifier.padding(vertical=4.dp)) } }
     OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),label={Text("Ask Sovran")})
     Row{
      Button(onClick={ val q=input.trim(); if(q.isNotEmpty()){ messages.add(ChatMessage("user",q)); input=""
       scope.launch{ val r=withContext(Dispatchers.IO){ runCatching{provider.chat(messages.toList())}.getOrElse{"Provider error: ${it.message}"} }
        messages.add(ChatMessage("assistant",r)) } } }){Text("Send")}
      Spacer(Modifier.width(8.dp)); Button(onClick=startService){Text("Start presence")}
      Spacer(Modifier.width(8.dp)); Button(onClick=stopService){Text("Stop")}
     }
     Text("Provider: ${provider.name}")
     Row{ Button(onClick={provider=LocalPlaceholderProvider()}){Text("On-device")}
      Spacer(Modifier.width(6.dp)); Button(onClick={provider=OllamaProvider()}){Text("Ollama")}
      Spacer(Modifier.width(6.dp)); Button(onClick={provider=CloudProvider()}){Text("Cloud")} }
    }
    "Models"->Column{
     Text("AI and keys > Models",style=MaterialTheme.typography.titleLarge)
     Text("1. GGUF — placeholder, engine Sprint 2")
     Text("2. LiteRT-LM — placeholder, engine Sprint 2")
     Text("3. Hugging Face paste-link — placeholder, Sprint 2")
     Button(onClick={picker.launch(arrayOf("*/*"))}){Text("Import model file (.gguf / .litertlm)")}
     Text(imported)
     Text("Small tiers planned by RAM: 0.5B default, 1.5B balanced, large only 8 GB+ with warning.")
    }
    "Safety"->Column{
     Text("Safety gates",style=MaterialTheme.typography.titleLarge)
     Text("Refuse: banking, payment, password, OTP, card number")
     Text("Approve first: send, buy, pay, post, delete, submit, call")
     Text("Example check 'send message': ${SafetyGate.check("send message")}")
     Text("Example check 'open banking app': ${SafetyGate.check("open banking app")}")
    }
    else->Column{
     Text("Status",style=MaterialTheme.typography.titleLarge)
     Text("Green: UI, providers interface, foreground service, Room recursive_triggers, safety rules")
     Text("Yellow: import picker only; GGUF/LiteRT/HF placeholders; sherpa static AAR planned")
     Text("Grey: wake word, on-device inference, app control, calls, sandbox")
     Text("Tap test: Chat > Send; Models > Import; Safety; Start presence > notification")
    }
   }
  }
 } }
}
