package com.opendive.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2FeaturesTest {

    @Test fun contactNameCallingParses() {
        val c1 = DirectIntents.parse("Amma ki call chey") as? DirectIntents.Parsed.CallContact
        assertEquals("Amma", c1?.name)

        val c2 = DirectIntents.parse("call Ravi") as? DirectIntents.Parsed.CallContact
        assertEquals("Ravi", c2?.name)

        val c3 = DirectIntents.parse("రవి కి కాల్ చెయ్") as? DirectIntents.Parsed.CallContact
        assertEquals("రవి", c3?.name)
    }

    @Test fun whatsAppDirectMessagesParse() {
        val w1 = DirectIntents.parse("Ravi ki hi ani whatsapp pampu") as? DirectIntents.Parsed.WhatsApp
        assertEquals("Ravi", w1?.target)
        assertEquals("hi", w1?.message)

        val w2 = DirectIntents.parse("send hello to 9876543210 on whatsapp") as? DirectIntents.Parsed.WhatsApp
        assertEquals("9876543210", w2?.target)
        assertEquals("hello", w2?.message)

        val w3 = DirectIntents.parse("whatsapp amma good morning") as? DirectIntents.Parsed.WhatsApp
        assertEquals("amma", w3?.target)
        assertEquals("good morning", w3?.message)
    }

    @Test fun teluguScriptDetectionWorks() {
        assertTrue(DirectIntents.isTeluguText("నమస్కారం రాకీ!"))
        assertTrue(DirectIntents.isTeluguText("క్లాక్ ఓపెన్ చెయ్"))
        assertFalse(DirectIntents.isTeluguText("Yes Rockey!"))
        assertFalse(DirectIntents.isTeluguText("Opening YouTube"))
    }

    @Test fun torchAndBriefingParse() {
        assertEquals(DirectIntents.Parsed.Torch(true), DirectIntents.parse("torch on chey"))
        assertEquals(DirectIntents.Parsed.Torch(false), DirectIntents.parse("torch off"))
        assertEquals(DirectIntents.Parsed.Torch(true), DirectIntents.parse("టార్చ్ ఆన్ చెయ్"))
        assertEquals(DirectIntents.Parsed.Torch(false), DirectIntents.parse("టార్చ్ ఆఫ్ చెయ్"))
        assertEquals(DirectIntents.Parsed.Briefing, DirectIntents.parse("briefing"))
        assertEquals(DirectIntents.Parsed.Briefing, DirectIntents.parse("phone status"))
    }

    @Test fun wakeWordMatchesAnywhereInNoise() {
        assertEquals("open clock", TeluguCommands.matchWakeWord("some noise hey rocky open clock"))
        assertEquals("turn on torch", TeluguCommands.matchWakeWord("okay rockey turn on torch"))
        assertEquals("", TeluguCommands.matchWakeWord("background sound hey rockie"))
    }

    @Test fun speechCleaningFixesVoiceCommands() {
        assertEquals("open YouTube", TeluguCommands.cleanSpeech("please open YouTube."))
        assertEquals("call Amma", TeluguCommands.cleanSpeech("ok, call Amma!"))
        assertEquals("turn on torch", TeluguCommands.cleanSpeech("can you turn on torch?"))
        assertEquals(
            DirectIntents.Parsed.CallContact("Amma"),
            DirectIntents.parse("please call Amma.")
        )
        assertEquals(
            DirectIntents.Parsed.Torch(true),
            DirectIntents.parse("hey, torch on please!")
        )
        assertEquals(
            "open YouTube",
            TeluguCommands.normalize("please YouTube open chey.")
        )
    }

    @Test fun smsAndResearchCommandsParse() {
        val s1 = DirectIntents.parse("Amma ki reached home ani sms pampu") as? DirectIntents.Parsed.Sms
        assertEquals("Amma", s1?.target)
        assertEquals("reached home", s1?.message)

        val s2 = DirectIntents.parse("send sms to 9876543210 hello bro") as? DirectIntents.Parsed.Sms
        assertEquals("9876543210", s2?.target)
        assertEquals("hello bro", s2?.message)

        val r1 = DirectIntents.parse("research artificial intelligence") as? DirectIntents.Parsed.Research
        assertEquals("artificial intelligence", r1?.query)

        val r2 = DirectIntents.parse("who is Abdul Kalam?") as? DirectIntents.Parsed.Research
        assertEquals("Abdul Kalam", r2?.query)

        val r3 = DirectIntents.parse("హైదరాబాద్ గురించి చెప్పు") as? DirectIntents.Parsed.Research
        assertEquals("హైదరాబాద్", r3?.query)
    }

    @Test fun openAppCompletesCleanlyAndBareAppsOpen() {
        val home = ScreenSnapshot(packageName = "com.android.launcher", nodes = emptyList())
        val first = RulePlanner.decide("open YouTube", home, emptyList())
        assertEquals(Action.Kind.OPEN_APP, first?.kind)
        assertEquals("YouTube", first?.target)

        val afterOpen = listOf(Step(Action(Action.Kind.OPEN_APP, target = "YouTube"), "x", "y"))
        val second = RulePlanner.decide("open YouTube", home, afterOpen)
        assertEquals(Action.Kind.DONE, second?.kind)

        val bare = RulePlanner.decide("whatsapp", home, emptyList())
        assertEquals(Action.Kind.OPEN_APP, bare?.kind)
        assertEquals("Whatsapp", bare?.target)
    }
}
