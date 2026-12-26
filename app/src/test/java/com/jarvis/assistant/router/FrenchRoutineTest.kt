package com.jarvis.assistant.router

import org.junit.Assert.assertEquals
import org.junit.Test

class FrenchRoutineTest {
    @Test fun runsARoutineByNameAndKeepsItsAccents() {
        assertEquals("run routine Étude", FrenchCommands.toEnglish("Lance la routine Étude."))
        assertEquals("run routine soirée", FrenchCommands.toEnglish("démarre routine soirée"))
        assertEquals("continue routine", FrenchCommands.toEnglish("continuer la routine"))
        assertEquals("open youtube", FrenchCommands.toEnglish("lance YouTube"))
    }
}
