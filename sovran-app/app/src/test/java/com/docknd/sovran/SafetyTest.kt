package com.docknd.sovran
import org.junit.Test; import org.junit.Assert.*
class SafetyTest{
 @Test fun gates(){ assertEquals(Gate.REFUSE,SafetyGate.check("open banking app"))
  assertEquals(Gate.APPROVE,SafetyGate.check("send message"))
  assertEquals(Gate.ALLOW,SafetyGate.check("open settings")) }
 @Test fun jsonEscapes(){ assertTrue(chatJson("m",listOf(ChatMessage("user","a\"b")),true).contains("a\\\"b")) }
}
