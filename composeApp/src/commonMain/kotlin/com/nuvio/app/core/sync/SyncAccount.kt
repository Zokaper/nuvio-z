package com.nuvio.app.core.sync

import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState

/** Whether there is an account to sync with. A variable only so tests can sign in without a server. */
internal object SyncAccount {
    var isSignedIn: () -> Boolean = {
        (AuthRepository.state.value as? AuthState.Authenticated)?.isAnonymous == false
    }
}
