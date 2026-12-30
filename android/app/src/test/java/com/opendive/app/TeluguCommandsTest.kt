package com.opendive.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeluguCommandsTest {

    private fun homeScreen() = ScreenSnapshot(
        packageName = "com.android.launcher",
        nodes = listOf(
            UiNode(text = "Clock", clickable = true),
            UiNode(text = "Settings", clickable = true),
            UiNode(text = "Timer", clickable = true)
        )
    )

    @Test fun wakeWordMatchesEnglishAndTeluguVariants() {
        assertEquals("open Clock", TeluguCommands.matchWakeWord("Rockey open Clock"))
        assertEquals("wifi on chey", TeluguCommands.matchWakeWord("Hey Rockey wifi on chey"))
        assertEquals("go back", TeluguCommands.matchWakeWord("Rocky, go back"))
        assertEquals("క్లాక్ ఓపెన్ చెయ్", TeluguCommands.matchWakeWord("రాకీ క్లాక్ ఓపెన్ చెయ్"))
        assertEquals("", TeluguCommands.matchWakeWord("Rockey"))
        assertEquals("", TeluguCommands.matchWakeWord("రాకీ"))
        assertNull(TeluguCommands.matchWakeWord("open YouTube"))
    }

    @Test fun tanglishOpenAndNavigationCommands() {
        val scr = homeScreen()
        val open = RulePlanner.decide("clock open chey", scr, emptyList())
        assertEquals(Action.Kind.OPEN_APP, open?.kind)
        assertEquals("clock", open?.target?.lowercase())

        assertEquals(Action.Kind.BACK, RulePlanner.decide("venakki vellu", scr, emptyList())?.kind)
        assertEquals(Action.Kind.HOME, RulePlanner.decide("home ki vellu", scr, emptyList())?.kind)

        val down = RulePlanner.decide("kindaki scroll chey", scr, emptyList())
        assertEquals(Action.Kind.SCROLL, down?.kind)
        assertEquals("down", down?.direction)

        val up = RulePlanner.decide("paiki scroll chey", scr, emptyList())
        assertEquals(Action.Kind.SCROLL, up?.kind)
        assertEquals("up", up?.direction)
    }

    @Test fun teluguScriptOpenAndNavigationCommands() {
        val scr = homeScreen()
        val open = RulePlanner.decide("క్లాక్ ఓపెన్ చెయ్", scr, emptyList())
        assertEquals(Action.Kind.OPEN_APP, open?.kind)
        assertEquals("Clock", open?.target)

        val yt = RulePlanner.decide("యూట్యూబ్ తెరువు", scr, emptyList())
        assertEquals(Action.Kind.OPEN_APP, yt?.kind)
        assertEquals("YouTube", yt?.target)

        assertEquals(Action.Kind.BACK, RulePlanner.decide("వెనక్కి వెళ్ళు", scr, emptyList())?.kind)
        assertEquals(Action.Kind.HOME, RulePlanner.decide("హోమ్ కి వెళ్ళు", scr, emptyList())?.kind)
        assertEquals(Action.Kind.SCROLL, RulePlanner.decide("కిందకి స్క్రోల్ చెయ్", scr, emptyList())?.kind)
        assertEquals(Action.Kind.SCROLL, RulePlanner.decide("పైకి స్క్రోల్ చెయ్", scr, emptyList())?.kind)
    }

    @Test fun searchTapTypeAndStopInTelugu() {
        val scr = homeScreen()
        val search = RulePlanner.decide("biryani search chey", scr, emptyList())
        assertEquals(Action.Kind.TYPE_AND_SEARCH, search?.kind)
        assertEquals("biryani", search?.text)

        val tap = RulePlanner.decide("timer tap chey", scr, emptyList())
        assertEquals(Action.Kind.TAP, tap?.kind)
        assertEquals("Timer", tap?.target)

        val type = RulePlanner.decide("hello rockey type chey", scr, emptyList())
        assertEquals(Action.Kind.TYPE, type?.kind)
        assertEquals("hello rockey", type?.text)

        assertTrue(RulePlanner.isStopCommand("aapu"))
        assertTrue(RulePlanner.isStopCommand("ఆపు"))
    }

    @Test fun recipesFlashlightSelfieAndTimerInTelugu() {
        val scr = homeScreen()
        assertEquals(
            Action.Kind.EXPAND_QUICK_SETTINGS,
            RulePlanner.decide("torch on chey", scr, emptyList())?.kind
        )
        assertEquals(
            Action.Kind.EXPAND_QUICK_SETTINGS,
            RulePlanner.decide("టార్చ్ ఆన్ చెయ్", scr, emptyList())?.kind
        )
        val selfie = RulePlanner.decide("selfie teeyu", scr, emptyList())
        assertEquals(Action.Kind.OPEN_APP, selfie?.kind)
        assertEquals("Camera", selfie?.target)

        val timerOnHome = RulePlanner.decide("5 నిమిషాల టైమర్", scr, emptyList())
        assertEquals(Action.Kind.TAP, timerOnHome?.kind)
        assertEquals("Timer", timerOnHome?.target)

        val bareHome = ScreenSnapshot(packageName = "com.android.launcher", nodes = listOf(UiNode(text = "Clock", clickable = true)))
        val timer = RulePlanner.decide("5 నిమిషాల టైమర్", bareHome, emptyList())
        assertEquals(Action.Kind.OPEN_APP, timer?.kind)
        assertEquals("Clock", timer?.target)
    }

    @Test fun instantOfflineRepliesWork() {
        val hi = RulePlanner.decide("namaskaram", homeScreen(), emptyList())
        assertEquals(Action.Kind.DONE, hi?.kind)
        assertTrue(hi?.answer?.contains("Rockey") == true)

        val who = RulePlanner.decide("nuvvu evaru", homeScreen(), emptyList())
        assertEquals(Action.Kind.DONE, who?.kind)
        assertTrue(who?.answer?.contains("Earth Alexa") == true)
    }
}
