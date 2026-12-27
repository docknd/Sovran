package com.docknd.sovran
enum class Gate{ALLOW,APPROVE,REFUSE}
object SafetyGate{
 private val refuse=listOf("bank","banking","payment","password","passcode","otp","one-time code","card number","paypal","wallet","authenticator","seed phrase","private key")
 private val approve=listOf("send","buy","pay","post","delete","submit","call","message","purchase","book","transfer","install","uninstall")
 private fun hit(a:String,words:List<String>)=words.any{w->Regex("(?i)(?<![a-z])"+Regex.escape(w)+"(?![a-z])").containsMatchIn(a)}
 fun check(action:String):Gate{val a=action.lowercase();if(hit(a,refuse))return Gate.REFUSE;if(hit(a,approve))return Gate.APPROVE;return Gate.ALLOW}
 fun checkUrl(url:String):Gate{if(hit(url.lowercase(),refuse))return Gate.REFUSE;return Gate.ALLOW}
}

/** Explicit sensitive-app policy. Keyword matching on free text is not enough
 *  for package names, so packages are judged by exact denylist, package-segment
 *  tokens, and fail-safe refusal of blank/malformed/uncertain contexts. */
object SensitiveAppPolicy{
 private val exact=setOf(
  "com.paypal.android.p2pmobile","com.google.android.apps.walletnfcrel","com.samsung.android.spay",
  "com.authy.authy","com.google.android.apps.authenticator2","org.keepassxc.keepassxc",
  "com.x8bit.bitwarden","com.lastpass.lpass","com.onepassword.android",
  "com.coinbase.android","com.binance.dev","com.monzo.monzo","com.revolut.revolut",
  "uk.co.starlingbank.android","com.barclays.android.barclaysmobilebanking",
  "uk.co.hsbc.hsbcukmobilebanking","com.lloydsbankinggroup.lloydsbank",
  "com.rbs.mobile.android.natwest","uk.co.santander.santanderuk","com.halifax.halifaxmobilebanking",
  "co.uk.nationwide.mobilebanking","com.android.settings","com.android.packageinstaller",
  "com.google.android.packageinstaller","com.android.permissioncontroller",
  "com.google.android.permissioncontroller")
 private val segmentTokens=setOf("bank","banking","paypal","wallet","payment","payments","crypto",
  "coinbase","binance","authenticator","password","passwords","keepass","bitwarden","lastpass",
  "onepassword","authy","monzo","revolut","starling","barclays","hsbc","lloyds","natwest",
  "santander","halifax","nationwide","trading","brokerage","investment","investments")
 fun checkPackage(pkg:String):Gate{
  val p=pkg.trim().lowercase()
  if(p.isBlank()||!Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$").matches(p))return Gate.REFUSE
  if(p in exact)return Gate.REFUSE
  val segments=p.split('.','_','-').filter{it.isNotBlank()}
  if(segments.any{it in segmentTokens})return Gate.REFUSE
  return Gate.ALLOW
 }
}
/** Pure, unit-testable revalidation performed by the Accessibility service
 *  immediately before tap/type/scroll. Returns a refusal reason, or null. */
object ControlPolicy{
 const val MAX_SNAPSHOT_AGE_MS=30000L
 fun validate(snapshotPkg:String,activePkg:String,snapshotWindowId:Int,activeWindowId:Int,
              updatedAt:Long,now:Long,screenHasPassword:Boolean,
              targetIsPassword:Boolean=false,expectedLabel:String?=null,actualLabel:String?=null,
              expectedIdentity:String?=null,actualIdentity:String?=null):String?{
  if(updatedAt<=0||now<updatedAt||now-updatedAt>MAX_SNAPSHOT_AGE_MS)
   return "Screen snapshot is stale — Read screen again, then approve"
  if(snapshotPkg.isBlank()||activePkg.isBlank()||snapshotPkg!=activePkg)
   return "Refused: active app changed since approval — nothing done. Read screen again"
  if(snapshotWindowId!=activeWindowId)
   return "Refused: active window changed since approval — nothing done. Read screen again"
  if(SensitiveAppPolicy.checkPackage(activePkg)==Gate.REFUSE)
   return "Refused: sensitive or uncertain app context"
  if(screenHasPassword||targetIsPassword)
   return "Refused: password field on screen — Sovran never taps or types there"
  if(expectedLabel!=null&&(expectedLabel.isBlank()||expectedLabel!=actualLabel))
   return "Screen changed since approval — nothing done. Read screen again"
  if(expectedIdentity!=null&&(expectedIdentity.isBlank()||expectedIdentity!=actualIdentity))
   return "Screen element changed since approval — nothing done. Read screen again"
  return null
 }
}
