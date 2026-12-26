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

    @Test fun understandsCameraAndFlashlightOrders() {
        fun parse(text: String) = FastCommandRouter.parse(FrenchCommands.toEnglish(text))
        assertEquals(FastCommand.BlinkFlashlight, parse("Clignote la lampe"))
        assertEquals(FastCommand.Screenshot, parse("Prend un capture d’écran"))
        assertEquals(FastCommand.Capture(video = false, front = false), parse("Prends une photo"))
        assertEquals(FastCommand.Capture(video = false, front = true), parse("Prends un selfie"))
        assertEquals(FastCommand.Capture(video = true, front = false), parse("Prends une vidéo"))
    }
}
