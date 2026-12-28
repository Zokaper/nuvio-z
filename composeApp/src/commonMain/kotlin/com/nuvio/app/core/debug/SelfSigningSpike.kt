package com.nuvio.app.core.debug

/**
 * Phase 2 (`PLAN-nuvio-z-self-signing.md`): Nuvio Z keeping itself signed without SideStore.
 *
 * [platform] is non-null only in an iOS build linked with the installer's Rust core (`NUVIO_IOS_SELF_SIGNING`),
 * which is also the availability flag for the debug rows in Advanced settings, the same way
 * [SelfTestHooks.launch] is. Results are the library's JSON unless a member says otherwise.
 */
internal object SelfSigningSpike {
    var platform: SelfSigningPlatform? = null
}

/** The VPN app that leads back to this iPhone. Apple removed LocalDevVPN from the App Store in December 2026. */
internal enum class SigningTunnel(
    /** What the VPN is called in Shortcuts, and in WireGuard's own list (`TUNNEL_NAME` in the signer). */
    val vpnName: String,
) { LocalDevVpn("LocalDevVPN"), WireGuard("NuvioZ") }

internal interface SelfSigningPlatform {
    /** What this iPhone uses: what the person chose, else LocalDevVPN where it is installed, else WireGuard. Main thread. */
    fun tunnel(): SigningTunnel

    fun useTunnel(tunnel: SigningTunnel)

    fun localDevVpnInstalled(): Boolean

    /** Connects to the phone through the VPN by both routes and lists its apps. */
    suspend fun probe(): String

    /** This app's bundle ids and when the profile embedded in it expires. Reads the bundle only. */
    suspend fun status(): String

    /**
     * When this copy stops opening (the later of its own signature and the newest renewal), as a short date
     * for the person, or null when unknown. Reads the bundle and what was remembered; no network.
     */
    suspend fun signedUntilLabel(): String?

    /** An ISO-8601 instant as this iPhone shows a date ("25 Oct 2026"), or null if it doesn't parse. */
    fun localDate(iso: String): String?

    /** The same with the time ("25 Oct 2026, 04:00"). */
    fun localDateTime(iso: String): String?

    /** The newest profile the phone has installed for each of this app's bundle ids, over the VPN. */
    suspend fun installedProfiles(): String

    /** Makes this iPhone's file for the WireGuard app and opens the share sheet, where WireGuard takes it. Call on the main thread. Null, or what went wrong. */
    fun shareWireGuardFile(): String?

    /** Whether the phone answers through the VPN right now (a quick connect, no Apple). */
    suspend fun vpnReachable(): Boolean

    /** The same through [tunnel] itself: with WireGuard, LocalDevVPN being on doesn't count. */
    suspend fun reachableThrough(tunnel: SigningTunnel): Boolean

    /**
     * Renews this app the way SideStore does (Apple sign-in, fresh profiles installed on the phone), waiting for a
     * person: Apple's code is answered through [waitingForCode] and [answerCode]. A null [password] means the saved
     * one; [remember] saves a typed one to this iPhone's Keychain for unattended renewals.
     */
    suspend fun refresh(email: String, password: String?, remember: Boolean): String

    /** Renews with the saved account and never waits for a person (Shortcuts, opening the app, background). */
    suspend fun refreshSaved(trigger: String): String

    /** True while a sign-in waits for the code Apple sent to the account's devices. */
    fun waitingForCode(): Boolean

    /** Answers that wait with a code, or null to give up. */
    fun answerCode(code: String?)

    /** Asks Apple for a new code while a sign-in waits for one (the old one was dismissed unread). */
    fun resendCode()

    /** While an update waits for the person to pick certificates to revoke: the list, otherwise null. */
    fun pendingCertificates(): String?

    /** Answers that wait with serials to revoke, or null to stop. */
    fun answerCertificates(serials: List<String>?)

    /** Signs and installs a newer IPA (https URL or a path on this phone) over this app with the saved account. */
    suspend fun installUpdate(source: String, sha256: String?): String

    /** The running update's `{ stage, fraction }`, otherwise null. */
    fun updateProgress(): String?

    /** The IPA the installer left for the update test, if it is there. A path. */
    fun updateTestIpa(): String?

    /** The email of the account saved for unattended renewals, if any. Never the password. */
    fun savedAccount(): String?

    fun forgetAccount()

    /** Forgets this iPhone's sign-in identity with Apple (the fix for -22410 "try again"). */
    suspend fun resetSignIn(): String

    /** The last renewal as recorded `{ at, trigger, ok, kind, code, summary, route, expires }`, or null. */
    fun lastRefresh(): String?

    /** Every check in order, as one plain-text block for a remote tester to paste back. */
    suspend fun testReport(): String

    /**
     * Whether the daily refresh is set up on this iPhone (per device, not per profile): the person said so, or the
     * Shortcuts action has renewed on two different days, which only an automation does.
     */
    fun automationSetUp(): Boolean

    fun markAutomationSetUp(done: Boolean)

    /** The VPN the daily refresh was set up with, or null when it is not set up. Another one than [tunnel] has to be changed in Shortcuts. */
    fun automationTunnel(): SigningTunnel?
}
