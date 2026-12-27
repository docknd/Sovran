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
 fun speak(text:String){if(tts==null){tts=TextToSpeech(ctx){if(it==TextToSpeech.SUCCESS){tts?.language=Locale.UK;tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"sovran")}}}else tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"sovran")}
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
 fun startWake(onWake:()->Unit,onStatus:(String)->Unit){
  wakeOn=true;onStatus("Wake ON (experimental recogniser-based — say 'Hey Sovran'. Not a true keyword spotter yet; keep app open.)")
  fun loop(){if(!wakeOn)return;listen({},{t->if(t.lowercase().contains("sovran")){wakeOn=false;speak("Yes?");onWake()}else loop()},{onStatus(it);if(wakeOn)loop()})}
  loop()
 }
 fun stopWake(){wakeOn=false;stop()}
 fun stop(){listening=false;runCatching{sr?.stopListening()};runCatching{sr?.destroy()};sr=null}
}
