package com.opendive.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectIntentsTest {

    @Test fun volumeCommandsEnglishTanglishAndTelugu() {
        assertEquals(
            DirectIntents.Parsed.Volume(DirectIntents.Parsed.Volume.Kind.UP),
            DirectIntents.parse("volume penchu")
        )
        assertEquals(
            DirectIntents.Parsed.Volume(DirectIntents.Parsed.Volume.Kind.UP),
            DirectIntents.parse("వాల్యూమ్ పెంచు")
        )
        assertEquals(
            DirectIntents.Parsed.Volume(DirectIntents.Parsed.Volume.Kind.DOWN),
            DirectIntents.parse("volume tagginchu")
        )
        assertEquals(
            DirectIntents.Parsed.Volume(DirectIntents.Parsed.Volume.Kind.MUTE),
            DirectIntents.parse("mute chey")
        )
        assertEquals(
            DirectIntents.Parsed.Volume(DirectIntents.Parsed.Volume.Kind.UNMUTE),
            DirectIntents.parse("unmute")
        )
    }

    @Test fun timeDateAndBatteryCommands() {
        assertEquals(DirectIntents.Parsed.Time, DirectIntents.parse("time enti"))
        assertEquals(DirectIntents.Parsed.Time, DirectIntents.parse("టైమ్ ఎంత"))
        assertEquals(DirectIntents.Parsed.DateInfo, DirectIntents.parse("ee roju date enti"))
        assertEquals(DirectIntents.Parsed.Battery, DirectIntents.parse("battery entha"))
        assertEquals(DirectIntents.Parsed.Battery, DirectIntents.parse("బ్యాటరీ ఎంత"))
    }

    @Test fun youtubeAndMapsDirectSearch() {
        val yt = DirectIntents.parse("youtube lo telugu songs play chey") as? DirectIntents.Parsed.YouTube
        assertEquals("telugu songs", yt?.query)

        val yt2 = DirectIntents.parse("play lofi beats on youtube") as? DirectIntents.Parsed.YouTube
        assertEquals("lofi beats", yt2?.query)

        val maps = DirectIntents.parse("maps lo hyderabad airport vethuku") as? DirectIntents.Parsed.Maps
        assertEquals("hyderabad airport", maps?.place)
    }

    @Test fun alarmAndDialerParsing() {
        val a1 = DirectIntents.parse("6:30 am ki alarm pettu") as? DirectIntents.Parsed.Alarm
        assertEquals(6, a1?.hour24)
        assertEquals(30, a1?.minute)

        val a2 = DirectIntents.parse("set alarm 7 pm") as? DirectIntents.Parsed.Alarm
        assertEquals(19, a2?.hour24)
        assertEquals(0, a2?.minute)

        val call = DirectIntents.parse("call 98765 43210") as? DirectIntents.Parsed.Dial
        assertEquals("9876543210", call?.number)

        assertNull(DirectIntents.parse("open Clock"))
    }

    @Test fun voskWakeWordVariantsMatch() {
        assertEquals("open clock", TeluguCommands.matchWakeWord("hey rockey open clock"))
        assertEquals("open youtube", TeluguCommands.matchWakeWord("hey rocky open youtube"))
        assertEquals("go back", TeluguCommands.matchWakeWord("hey rock key go back"))
        assertEquals("", TeluguCommands.matchWakeWord("hey rockie"))
        assertEquals("", TeluguCommands.matchWakeWord("raaki"))
        assertTrue(TeluguCommands.matchWakeWord("hey rockey")?.isEmpty() == true)
    }
}
