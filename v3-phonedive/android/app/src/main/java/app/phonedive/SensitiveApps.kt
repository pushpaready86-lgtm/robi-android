package app.phonedive

/**
 * Banking, UPI, wallet, authenticator, and password-manager shield.
 * Blocks cloud screenshot uploads automatically when sensitive apps are in the foreground.
 */
object SensitiveApps {
    private val exactPackages = setOf(
        // Indian UPI & payment apps
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.dreamplug.androidapp", // CRED
        "indwin.c3.shareapp", // Slice
        "money.jupiter",
        "com.epifi.paisa",
        "com.fampay.in",
        "com.freecharge.android",
        "com.mobikwik_new",
        "com.amazon.mShop.android.shopping",
        // Major Indian banks
        "com.sbi.lotusintouch",
        "com.sbi.SBIFreedomPlus",
        "com.snapwork.hdfc",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile",
        "com.Version1", // PNB One
        "com.canarabank.mobility",
        "com.infrasoft.uboi",
        "com.bankofbaroda.mconnect",
        "com.fss.indus",
        "com.idfcfirstbank.optimus",
        "com.yesbank.yesmobile",
        // Password managers & 2FA authenticators
        "com.x8bit.bitwarden",
        "com.onepassword.android",
        "keepass2android.keepass2android",
        "com.lastpass.lpandroid",
        "com.dashlane",
        "com.google.android.apps.authenticator2",
        "com.authy.authy",
        "com.azure.authenticator",
        // System lock/biometric screens
        "com.android.systemui.biometric",
    )

    private val keywords = listOf(
        "netbanking", "mobilebanking", "authenticator", "bitwarden",
        "onepassword", "keepass", "lastpass", "paytm", "phonepe",
    )

    fun isSensitive(pkg: String?): Boolean {
        val p = pkg?.trim()?.lowercase().orEmpty()
        if (p.isEmpty()) return false
        if (p in exactPackages) return true
        return keywords.any { p.contains(it) }
    }
}
