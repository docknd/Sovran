package com.docknd.sovran
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale
// Single mic owner: one SpeechRecognizer instance, wake and press-to-talk share it, never run together.
class VoiceEngine(private val ctx:Context){
 private var sr:SpeechRecognizer?=null; private var tts:TextToSpeech?=null
 @Volatile var listening=false; @Volatile var wakeOn=false
 @Volatile var wakeDetections=0; private var backoffMs=1000L
 private val handler=android.os.Handler(android.os.Looper.getMainLooper())
 @Volatile private var speakingUntil=0L
 fun speak(text:String){speakingUntil=System.currentTimeMillis()+1200+text.length*70L;if(tts==null){tts=TextToSpeech(ctx){if(it==TextToSpeech.SUCCESS){tts?.language=Locale.UK;tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"sovran")}}}else tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"sovran")}
 fun stopSpeak(){tts?.stop()}
 fun listen(onPartial:(String)->Unit,onFinal:(String)->Unit,onError:(String)->Unit){
  stop(); if(!SpeechRecognizer.isRecognitionAvailable(ctx)){onError("Speech recognition not available on this device");return}
  sr=SpeechRecognizer.createSpeechRecognizer(ctx);listening=true
  sr?.setRecognitionListener(object:RecognitionListener{
   override fun onReadyForSpeech(p:Bundle?){onPartial("Listening… speak now")}
   override fun onBeginningOfSpeech(){}
   override fun onRmsChanged(r:Float){onPartial("Listening… level ${r.toInt()} dB")}
   override fun onBufferReceived(b:ByteArray?){}
   override fun onEndOfSpeech(){}
   override fun onError(e:Int){listening=false;onError(when(e){9->"Microphone permission denied — allow it in Android Settings > Apps > Sovran > Permissions";10->"Speech service busy (error 10) — wait a moment and tap again";7->"Didn't catch that — try again closer";1,2,12,13->"Speech needs network or offline voice pack — check connection / download offline speech in Android settings";else->"Speech error $e — tap to retry"})}
   override fun onResults(r:Bundle?){listening=false;val t=r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty();if(t.isBlank())onError("Didn't catch that")else onFinal(t)}
   override fun onPartialResults(r:Bundle?){r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)}
   override fun onEvent(t:Int,p:Bundle?){}
  })
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
   putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-GB");putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
   putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)}
  sr?.startListening(i)
 }
 // Experimental wake: recogniser-based, honestly NOT a true always-on keyword spotter yet.
 // Reliability hardening: exponential backoff (no error-10 hammering), auto-off after
 // 5 quiet minutes, never listens while Sovran itself is speaking, detection counter
 // for calibration. True sherpa-onnx KWS remains yellow until a static AAR is verified.
 fun startWake(onWake:()->Unit,onStatus:(String)->Unit){
  wakeOn=true;backoffMs=1000L
  onStatus("Wake ARMED (experimental recogniser-based — say 'Hey Sovran'. Auto-off in 5 min. Not a true keyword spotter yet; keep app open.)")
  handler.postDelayed({if(wakeOn){stopWake();onStatus("Wake auto-off after 5 quiet minutes — tap Hey Sovran to re-arm")}},5*60*1000L)
  fun loop(){
   if(!wakeOn)return
   val wait=maxOf(0L,speakingUntil-System.currentTimeMillis())
   if(wait>0){handler.postDelayed({loop()},wait);return}
   listen({},{t->
     backoffMs=1000L
     if(t.lowercase().contains("sovran")){wakeDetections++;wakeOn=false;speak("Yes?");onWake()}
     else handler.postDelayed({loop()},400)
    },{err->
     onStatus("$err — wake retrying in ${backoffMs/1000}s (detections so far: $wakeDetections)")
     if(wakeOn){handler.postDelayed({loop()},backoffMs);backoffMs=minOf(backoffMs*2,30000L)}
    })}
  loop()
 }
 fun stopWake(){wakeOn=false;handler.removeCallbacksAndMessages(null);stop()}
 fun stop(){listening=false;runCatching{sr?.stopListening()};runCatching{sr?.destroy()};sr=null}
}
