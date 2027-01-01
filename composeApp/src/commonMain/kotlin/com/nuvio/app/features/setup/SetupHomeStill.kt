package com.nuvio.app.features.setup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nuvio.app.core.ui.NuvioNavigationBar
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_nav_downloads
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.sidebar_library
import nuvio.composeapp.generated.resources.sidebar_search
import org.jetbrains.compose.resources.stringResource

/**
 * The nav bar, drawn for looks only.
 *
 * No `hazeState`: `NuvioNavigationBar` deepens its own tint when none is supplied. Advanced Setup's
 * Home preview draws it; the still of Home this file is named after went with the Welcome page
 * (simpler setup, 2027-01-01).
 *
 * ⚠ Home is drawn selected because that is the tab a first launch lands on. The Settings tab in
 * the real bar is a `ProfileSwitcherTab`, which reads `ProfileRepository`; it is left out rather
 * than faked, and four items still read as the app's nav bar.
 *
 * `NavItem` is a member of `NuvioNavigationBar`'s content receiver, so it needs no import.
 */
@Composable
internal fun SetupStillNavigationBar(modifier: Modifier = Modifier) {
    NuvioNavigationBar(modifier = modifier.fillMaxWidth()) {
        NavItem(
            selected = true,
            onClick = {},
            icon = Icons.Filled.Home,
            contentDescription = stringResource(Res.string.compose_nav_home),
            label = stringResource(Res.string.compose_nav_home),
        )
        NavItem(
            selected = false,
            onClick = {},
            icon = Res.drawable.sidebar_search,
            contentDescription = stringResource(Res.string.compose_nav_search),
            label = stringResource(Res.string.compose_nav_search),
        )
        NavItem(
            selected = false,
            onClick = {},
            icon = Res.drawable.sidebar_library,
            contentDescription = stringResource(Res.string.compose_nav_library),
            label = stringResource(Res.string.compose_nav_library),
        )
        NavItem(
            selected = false,
            onClick = {},
            icon = Icons.Filled.Download,
            contentDescription = stringResource(Res.string.compose_nav_downloads),
            label = stringResource(Res.string.compose_nav_downloads),
        )
    }
}
