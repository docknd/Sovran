package com.docknd.sovran
import org.junit.Assert.*
import org.junit.Test
class HardeningTest{
 @Test fun safetyWordBoundaries(){
  assertEquals(Gate.REFUSE,SafetyGate.check("open my bank"))
  assertEquals(Gate.ALLOW,SafetyGate.check("embankment walk"))
  assertEquals(Gate.APPROVE,SafetyGate.check("send this"))
  assertEquals(Gate.REFUSE,SafetyGate.check("seed phrase"))
 }
 @Test fun passwordClasses(){
  repeat(50){val p=PersonaGen.password();assertEquals(20,p.length)
   assertTrue(p.any{it.isUpperCase()});assertTrue(p.any{it.isLowerCase()});assertTrue(p.any{it.isDigit()})}
 }
 @Test fun scrubHidesSecrets(){
  assertFalse(scrub("card 1234567812345678").contains("12345678"))
  assertFalse(scrub("otp: 123456").contains("123456"))
 }
}
