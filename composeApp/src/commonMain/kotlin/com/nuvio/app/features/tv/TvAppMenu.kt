package com.nuvio.app.features.tv

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.AppScreenTab
import com.nuvio.app.core.ui.RemoteInput
import com.nuvio.app.features.profiles.ActiveProfileMiniAvatar
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_profile
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.compose_nav_settings
import nuvio.composeapp.generated.resources.compose_nav_social
import nuvio.composeapp.generated.resources.sidebar_library
import nuvio.composeapp.generated.resources.sidebar_search
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The app's destinations as the TV's menu. The profile on top leads to the profile picker. */
@Composable
internal fun TvAppMenu(
    selectedTab: AppScreenTab,
    focus: TvFocus,
    socialEnabled: Boolean,
    socialUnread: Boolean,
    onTabSelected: (AppScreenTab) -> Unit,
    onSwitchProfile: () -> Unit,
) {
    val profiles by remember { ProfileRepository.state }.collectAsStateWithLifecycle()
    val avatars by remember { AvatarRepository.avatars }.collectAsStateWithLifecycle()
    val enter = {
        val onHome = focus.homeActive && runCatching { focus.home.requestFocus() }.isSuccess &&
            RemoteInput.selfDriven != com.nuvio.app.core.ui.RemoteSurface.Menu
        if (!onHome) RemoteInput.enterPage()
    }

    @Composable
    fun tab(tab: AppScreenTab, label: String, icon: Painter, badge: Boolean = false) = TvMenuItem(
        label = label,
        selected = selectedTab == tab,
        badge = badge,
        onOpen = {
            if (selectedTab == tab) {
                enter()
            } else {
                onTabSelected(tab)
                // Home takes the remote by itself as soon as it is the page on screen.
                if (tab != AppScreenTab.Home) RemoteInput.enterPage()
            }
        },
    ) { color -> Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp)) }

    val items = buildList {
        add(
            TvMenuItem(
                label = profiles.activeProfile?.name?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.compose_nav_profile),
                selected = false,
                onOpen = onSwitchProfile,
            ) { _: Color -> ActiveProfileMiniAvatar(profiles.activeProfile, avatars, selected = false, size = 32) },
        )
        add(tab(AppScreenTab.Home, stringResource(Res.string.compose_nav_home), rememberVectorPainter(Icons.Filled.Home)))
        add(tab(AppScreenTab.Search, stringResource(Res.string.compose_nav_search), painterResource(Res.drawable.sidebar_search)))
        add(tab(AppScreenTab.Library, stringResource(Res.string.compose_nav_library), painterResource(Res.drawable.sidebar_library)))
        if (socialEnabled) {
            add(
                tab(
                    AppScreenTab.Social,
                    stringResource(Res.string.compose_nav_social),
                    rememberVectorPainter(Icons.Filled.People),
                    badge = socialUnread,
                ),
            )
        }
        add(tab(AppScreenTab.Settings, stringResource(Res.string.compose_nav_settings), rememberVectorPainter(Icons.Filled.Settings)))
    }
    TvMenu(items = items, focus = focus, onLeave = enter)
}
