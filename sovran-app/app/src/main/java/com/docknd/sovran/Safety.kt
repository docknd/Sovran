package com.docknd.sovran
enum class Gate { ALLOW, APPROVE, REFUSE }
object SafetyGate {
 private val refuse=listOf("bank","payment","password","otp","one-time code","card number")
 private val approve=listOf("send","buy","pay","post","delete","submit","call")
 fun check(action:String):Gate{
  val a=action.lowercase()
  if(refuse.any{a.contains(it)}) return Gate.REFUSE
  if(approve.any{a.contains(it)}) return Gate.APPROVE
  return Gate.ALLOW
 }
}
