package com.nuvio.app.features.setup

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Device Setup on demand, from Settings → This phone/TV/computer. The gate opens it over the mounted app.
 *
 * ⚠ **A process-wide request rather than a callback threaded through the shell.** Settings lives several
 * upstream-owned composables below `AppGate`, and on iOS it runs in a *different* `AppGate` from the one
 * that draws overlays. A request the overlay gate collects cannot be lost by a host that forgot a lambda.
 */
object DeviceSetupLauncher {
    private val requestChannel = Channel<Unit>(Channel.CONFLATED)
    internal val requests: Flow<Unit> = requestChannel.receiveAsFlow()

    fun open() {
        requestChannel.trySend(Unit)
    }
}
