package com.nuvio.app.core.time

import platform.Foundation.NSCalendar
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

// Release dates are Gregorian. An iPhone's own calendar may not be (Hijri, Buddhist, Japanese), and Foundation uses that one
// unless told otherwise: today became "1448-07-19", and the calendar's grid of December stood under "Jumada II".

internal fun gregorianCalendar(): NSCalendar = NSCalendar(calendarIdentifier = "gregorian")

/** Reads and writes dates meant for the code, in the phone's time zone. */
internal fun isoDateFormatter(pattern: String): NSDateFormatter = NSDateFormatter().apply {
    locale = NSLocale(localeIdentifier = "en_US_POSIX")
    calendar = gregorianCalendar()
    dateFormat = pattern
}

/** [localeTag]'s language with Gregorian months and years. A region such as Saudi Arabia brings its own calendar along. */
internal fun gregorianLocale(localeTag: String): NSLocale =
    NSLocale(localeIdentifier = localeTag.substringBefore("-u-").replace('-', '_') + "@calendar=gregorian")
