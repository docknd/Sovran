package com.docknd.sovran
import org.junit.Assert.*
import org.junit.Test
class ReviewCorrectionTest{
 private fun v(now:Long=2000,snapPkg:String="com.example.notes",activePkg:String="com.example.notes",
  snapWin:Int=7,activeWin:Int=7,updated:Long=1000,screenPw:Boolean=false,targetPw:Boolean=false,
  expLabel:String?="Save",actLabel:String?="Save",expId:String?="id1",actId:String?="id1")=
  ControlPolicy.validate(snapPkg,activePkg,snapWin,activeWin,updated,now,screenPw,targetPw,expLabel,actLabel,expId,actId)
 @Test fun validContextAllowed(){assertNull(v())}
 @Test fun passwordTargetRefused(){assertNotNull(v(targetPw=true))}
 @Test fun passwordAnywhereOnScreenRefused(){assertNotNull(v(screenPw=true))}
 @Test fun staleSnapshotRefusedForScrollToo(){
  // scroll uses the same validate() with no element expectations
  assertNotNull(ControlPolicy.validate("com.example.notes","com.example.notes",7,7,1000,1000+30001,false))}
 @Test fun packageOrWindowChangeRefused(){
  assertNotNull(v(activePkg="com.example.other"));assertNotNull(v(activeWin=8))}
 @Test fun labelOrIdentityChangeRefused(){
  assertNotNull(v(actLabel="Delete"));assertNotNull(v(actId="id2"));assertNotNull(v(expLabel=""))}
 @Test fun sensitiveAppPolicyExplicitAndFailSafe(){
  assertEquals(Gate.REFUSE,SensitiveAppPolicy.checkPackage("com.paypal.android.p2pmobile"))
  assertEquals(Gate.REFUSE,SensitiveAppPolicy.checkPackage("com.example.banking"))
  assertEquals(Gate.REFUSE,SensitiveAppPolicy.checkPackage("uk.co.hsbc.hsbcukmobilebanking"))
  assertEquals(Gate.REFUSE,SensitiveAppPolicy.checkPackage(""))
  assertEquals(Gate.REFUSE,SensitiveAppPolicy.checkPackage("not a package"))
  assertEquals(Gate.ALLOW,SensitiveAppPolicy.checkPackage("com.example.embankment"))
  assertEquals(Gate.ALLOW,SensitiveAppPolicy.checkPackage("com.example.notes"))}
}
