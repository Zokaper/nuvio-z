package com.nuvio.app.features.settings

/** Which share of one of upstream's settings pages a technical page draws. Null is the whole page. */
internal enum class ZSettingsPart { Startup, Engine, Sound, ChoosingFiles, CrashReports, Discord }

internal fun ZSettingsPart?.shows(part: ZSettingsPart): Boolean = this == null || this == part
