package com.docknd.sovran
import org.junit.Assert.*
import org.junit.Test
class SafetyTest{
 @Test fun gates(){assertEquals(Gate.REFUSE,SafetyGate.check("open banking app"));assertEquals(Gate.APPROVE,SafetyGate.check("send message"));assertEquals(Gate.ALLOW,SafetyGate.check("what time is it"));assertEquals(Gate.REFUSE,SafetyGate.checkUrl("https://bank.example.com"))}
 @Test fun json(){assertTrue(chatJson("m",listOf(ChatMessage("user","hi \"x\""))).contains("hi"))}
 @Test fun scrubTest(){assertFalse(scrub("card 1234567890123456").contains("1234567890123456"))}
}
