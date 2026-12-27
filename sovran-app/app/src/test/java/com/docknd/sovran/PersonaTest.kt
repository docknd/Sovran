package com.docknd.sovran
import org.junit.Assert.*
import org.junit.Test
class PersonaTest{
 @Test fun passwordStrong(){val p=PersonaGen.password();assertEquals(20,p.length);assertNotEquals(p,PersonaGen.password())}
 @Test fun aliasValidation(){assertTrue(PersonaGen.validAlias(""));assertTrue(PersonaGen.validAlias("a@b.example"));assertFalse(PersonaGen.validAlias("not-an-email"))}
 @Test fun siteGate(){assertEquals(Gate.REFUSE,PersonaGen.siteGate("my bank login"));assertEquals(Gate.ALLOW,PersonaGen.siteGate("example.com"))}
 @Test fun nameGenerated(){assertTrue(PersonaGen.displayName().contains(" "))}
}
