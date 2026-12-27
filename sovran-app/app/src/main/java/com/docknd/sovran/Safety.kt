package com.docknd.sovran
enum class Gate{ALLOW,APPROVE,REFUSE}
object SafetyGate{
 private val refuse=listOf("bank","banking","payment","password","passcode","otp","one-time code","card number","paypal","wallet","authenticator","seed phrase","private key")
 private val approve=listOf("send","buy","pay","post","delete","submit","call","message","purchase","book","transfer","install","uninstall")
 private fun hit(a:String,words:List<String>)=words.any{w->Regex("(?i)(?<![a-z])"+Regex.escape(w)+"(?![a-z])").containsMatchIn(a)}
 fun check(action:String):Gate{val a=action.lowercase();if(hit(a,refuse))return Gate.REFUSE;if(hit(a,approve))return Gate.APPROVE;return Gate.ALLOW}
 fun checkUrl(url:String):Gate{if(hit(url.lowercase(),refuse))return Gate.REFUSE;return Gate.ALLOW}
}
