package com.nuvio.app.core

/** The first [T] in this throwable's cause chain. From upstream's `AuthSessionErrors.kt`, whose session rules Z does not use. */
internal inline fun <reified T : Throwable> Throwable.findCause(): T? {
    var current: Throwable? = this
    while (current != null) {
        if (current is T) return current
        current = current.cause
    }
    return null
}
