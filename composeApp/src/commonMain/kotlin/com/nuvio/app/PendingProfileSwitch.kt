package com.nuvio.app

import com.nuvio.app.features.profiles.NuvioProfile

/**
 * Nuvio Z: a profile the gate has been asked to open. An effect keyed on it does the work, so two
 * requests must differ even when they name the same profile: a start that asks again just as the first
 * opening ends goes from one to the other without a frame between them. Equal ones left the effect as
 * it was, and the app on "Who's watching?" with everything on it disabled (2027-01-02, Xiaomi box).
 */
internal data class PendingProfileSwitch(
    val profile: NuvioProfile,
    val syncOnEnter: Boolean,
    private val number: Int,
)

internal class ProfileSwitchRequests {
    private var made = 0

    /** [running] when it is already opening this, so that asking twice does not start it over. */
    fun next(running: PendingProfileSwitch?, profile: NuvioProfile, syncOnEnter: Boolean): PendingProfileSwitch =
        running?.takeIf { it.profile == profile && it.syncOnEnter == syncOnEnter }
            ?: PendingProfileSwitch(profile, syncOnEnter, ++made)
}
