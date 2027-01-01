package app.phonedive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression test suite for Earth Alexa custom features (wake word, Telugu, shield, updates). */
class EarthAlexaUnitTest {
    @Test fun heyRockeyWakeWordVariantsMatch() {
        assertTrue(WakeWordMatcher.matches("hey rockey open youtube", "Hey Rockey"))
        assertTrue(WakeWordMatcher.matches("Hey Rocky", "Hey Rockey"))
        assertTrue(WakeWordMatcher.matches("hey rokey", "Hey Rockey"))
        assertTrue(WakeWordMatcher.matches("hey raaki", "Hey Rockey"))
        assertTrue(WakeWordMatcher.matches("హే రాకీ", "Hey Rockey"))
        assertTrue(WakeWordMatcher.matches("రాకీ యూట్యూబ్ ఓపెన్ చెయ్యి", "Hey Rockey"))
        assertFalse(WakeWordMatcher.matches("open the settings app", "Hey Rockey"))
    }

    @Test fun teluguPhoneticSkeletonMatchesEnglishApps() {
        assertTrue(Telugu.has("యూట్యూబ్"))
        assertFalse(Telugu.has("youtube"))
        assertEquals(Telugu.skeleton("youtube"), Telugu.skeleton("యూట్యూబ్"))
        assertTrue(Telugu.toLatin("యూట్యూబ్").isNotBlank())
    }

    @Test fun sensitiveAppsShieldBlocksBankingAndUpi() {
        assertTrue(SensitiveApps.isSensitive("com.phonepe.app"))
        assertTrue(SensitiveApps.isSensitive("com.google.android.apps.nbu.paisa.user"))
        assertTrue(SensitiveApps.isSensitive("net.one97.paytm"))
        assertTrue(SensitiveApps.isSensitive("com.sbi.lotusintouch"))
        assertTrue(SensitiveApps.isSensitive("com.x8bit.bitwarden"))
        assertFalse(SensitiveApps.isSensitive("com.google.android.youtube"))
        assertFalse(SensitiveApps.isSensitive("com.whatsapp"))
    }

    @Test fun updatesUrlAndVersionComparisonWork() {
        assertEquals(
            "https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v4.4.0.apk",
            Updates.apkUrlFor("4.4.0")
        )
        assertTrue(Updates.isNewer("4.4.0", "4.3.0"))
        assertFalse(Updates.isNewer("4.3.0", "4.4.0"))
        assertFalse(Updates.isNewer("4.4.0", "4.4.0"))
    }
}
