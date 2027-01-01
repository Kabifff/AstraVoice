package com.kabifff.astravoice

import com.kabifff.astravoice.features.Persona
import com.kabifff.astravoice.features.Route
import com.kabifff.astravoice.features.Routing
import com.kabifff.astravoice.features.Routing.Situation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingTest {
    private val all = listOf("CoffeeTalk", "Claude", "Gemini")
    private fun choose(q: String = "what is rain", preferred: String? = null, ready: List<String> = all, online: Boolean = true, private: Boolean = false, over: Boolean = false) =
        Routing.choose(q, Situation(preferred, ready, online, private, over))
    private fun who(route: Route) = (route as? Route.To)?.assistant

    @Test fun privateQuestionsNeverReachACompany() {
        for (preferred in listOf(null, "Claude", "CoffeeTalk")) for (ready in listOf(all, listOf("Claude", "Gemini"), emptyList())) {
            for (route in listOf(choose("privately what is rain", preferred, ready), choose("what is rain offline", preferred, ready), choose(preferred = preferred, ready = ready, private = true),
                choose("what do they all think about rain privately", preferred, ready))) {
                assertTrue("$preferred $ready $route", route is Route.Nobody || who(route) == "CoffeeTalk")
            }
        }
    }
    @Test fun choosingCoffeeTalkNeverFallsBackToACompany() = assertTrue(choose(preferred = "CoffeeTalk", ready = listOf("Claude")) is Route.Nobody)
    @Test fun followsThePreference() {
        assertEquals("Gemini", who(choose(preferred = "Gemini")))
        assertEquals("CoffeeTalk", who(choose()))
        assertEquals("Claude", who(choose(ready = listOf("Claude"))))
    }
    @Test fun fallsBackToCoffeeTalkAndSaysSo() {
        for (route in listOf(choose(preferred = "Claude", online = false), choose(preferred = "Claude", over = true), choose(preferred = "Claude", ready = listOf("CoffeeTalk", "Gemini")))) {
            assertEquals("CoffeeTalk", who(route)); assertTrue((route as Route.To).fallback); assertTrue(route.reason.isNotBlank())
        }
        assertTrue(choose(preferred = "Claude", ready = listOf("Claude"), online = false) is Route.Nobody)
    }
    @Test fun comparisonsGoToEveryone() {
        assertEquals(Route.Everyone, choose("what do they all think about rain"))
        assertEquals("CoffeeTalk", who(choose("what do they all think about rain", ready = listOf("CoffeeTalk"))))
    }
    @Test fun ordinaryQuestionsAboutPrivacyAreNotPrivateRequests() = assertFalse(Routing.wantsPrivate("how do offline maps work"))

    @Test fun personasAddToTheBaseInstruction() {
        assertEquals("Base", Persona.system("Base", Persona.STANDARD, "ignored"))
        assertEquals("Base\n\n${Persona.CONCISE.instruction}", Persona.system("Base", Persona.CONCISE, "ignored"))
        assertEquals("Base\n\nTalk like a captain", Persona.system("Base", Persona.CUSTOM, " Talk like a captain "))
        assertEquals("Base", Persona.system("Base", Persona.CUSTOM, "  "))
        assertEquals(Persona.STANDARD, Persona.of("gone"))
    }
}
