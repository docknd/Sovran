package com.docknd.sovran
import android.app.*; import android.content.Intent; import android.os.IBinder
import androidx.core.app.NotificationCompat
class SovranService:Service(){
 override fun onBind(i:Intent?):IBinder?=null
 override fun onStartCommand(i:Intent?,f:Int,id:Int):Int{
  val ch="sovran"; val nm=getSystemService(NotificationManager::class.java)
  nm.createNotificationChannel(NotificationChannel(ch,"Sovran",NotificationManager.IMPORTANCE_LOW))
  val n=NotificationCompat.Builder(this,ch).setContentTitle("Sovran is present")
   .setContentText("Foreground service (While-In-Use media playback). Tap app to stop.")
   .setSmallIcon(android.R.drawable.ic_dialog_info).build()
  startForeground(1,n); return START_STICKY
 }
}
