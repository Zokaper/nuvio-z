package com.nuvio.app.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.features.mdblist.MdbListTracker
import com.nuvio.app.features.setup.AdvancedSetupLive
import com.nuvio.app.features.setup.SetupPageValues
import com.nuvio.app.features.setup.SetupStep
import com.nuvio.app.features.setup.setupAnswer
import com.nuvio.app.features.simkl.SimklAuthRepository
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.trakt.TraktAuthRepository
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppVersionPolicy
import com.nuvio.app.core.debug.SelfSigningSpike
import com.nuvio.app.core.build.NuvioZVersion
import com.nuvio.app.core.ui.NuvioSegment
import com.nuvio.app.core.ui.NuvioSegmentedChoice
import com.nuvio.app.core.ui.floatingNavigationGlowSupported
import com.nuvio.app.core.ui.isLiquidGlassNativeTabBarSupported
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.report.ProblemReports
import com.nuvio.app.features.report.ReportOrigin
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.whatsnew.WhatsNewBadge
import com.nuvio.app.isDesktop
import com.nuvio.app.isIos
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// String keys by wildcard: this file reads about forty, most of them upstream's own row copy.

/**
 * The navigation rows left Appearance → Display for their own page. Read by the one guard in
 * `AppearanceSettingsPage.kt`, so the move is a single switch rather than deleted upstream code.
 */
internal const val zNavigationHasOwnPage: Boolean = true

/**
 * Whether the Navigation page has anything to show here: Android's bar, the desktop layout, or iOS
 * 26's Liquid Glass tab bar. On iOS before 26 there is nothing, so the row is hidden (plan §1).
 */
internal fun zNavigationPageAvailable(): Boolean =
    !isIos || isLiquidGlassNativeTabBarSupported()

/** One line of the first page: a page of Settings, or something that is done at once. */
internal class ZMenuEntry(
    val key: String,
    val title: String,
    /** What it is for, where the name alone does not say. */
    val line: String? = null,
    /** The current answer, shown where there is room for it. */
    val value: String? = null,
    val badge: Boolean = false,
    /** Null for a row that leads to no page; [onClick] is what it does. */
    val page: SettingsPage? = null,
    val onClick: (() -> Unit)? = null,
)

internal class ZMenuGroup(val key: String, val title: String?, val entries: List<ZMenuEntry>)

/** What the first page does besides opening pages. */
internal class ZRootActions(
    val onAppIcon: () -> Unit,
    val onWhatsNew: (() -> Unit)?,
    val onRunSetupAgain: (() -> Unit)?,
)

/** The pages that are on the first page. Every other one is under one of them, see [zMenuPage]. */
private val zMenuPages = setOf(
    SettingsPage.ContentDiscovery, SettingsPage.Playback, SettingsPage.Downloads, SettingsPage.Language,
    SettingsPage.Subtitles, SettingsPage.SkippingAndControls, SettingsPage.Appearance, SettingsPage.PosterCustomization,
    SettingsPage.Homescreen, SettingsPage.MetaScreen, SettingsPage.Navigation, SettingsPage.Social,
    SettingsPage.Notifications, SettingsPage.Integrations, SettingsPage.Account, SettingsPage.KeepNuvioWorking,
    SettingsPage.ThisDevice, SettingsPage.About, SettingsPage.Advanced,
)

/** The page on the first page that this one is under, or itself. */
internal fun SettingsPage.zMenuPage(): SettingsPage? = when (this) {
    in zMenuPages -> this
    SettingsPage.LicensesAttributions, SettingsPage.SupportersContributors -> SettingsPage.About
    else -> previousPage()?.zMenuPage()
}

/**
 * The first page of Settings (approved 2027-01-01, `PLAN-simpler-setup-mockup.html`): four groups, with
 * everything technical behind one row at the end. A phone shows it as a page, a wide window and a TV as the
 * menu on the left (`ZSettingsWide.kt`).
 *
 * Upstream's `settingsRootContent` is kept, unused, so a sync does not fight over it.
 */
@Composable
internal fun zSettingsMenu(values: SetupPageValues, live: AdvancedSetupLive, actions: ZRootActions): List<ZMenuGroup> {
    val television = values.isTelevision
    val profiles by remember { ProfileRepository.state }.collectAsStateWithLifecycle()
    // An event released here has not been looked at yet. Opening What's New clears it.
    val news by WhatsNewBadge.pending.collectAsStateWithLifecycle()
    val signing = SelfSigningSpike.platform
    val signedUntil by produceState<String?>(null, signing) { value = signing?.signedUntilLabel() }

    @Composable
    fun page(page: SettingsPage, value: String? = null) =
        ZMenuEntry(page.name, zPageTitle(page), line = zPageLine(page)?.let { stringResource(it) }, value = value, page = page)

    return listOf(
        ZMenuGroup(
            "z-watching",
            stringResource(Res.string.zset_group_watching),
            listOfNotNull(
                page(
                    SettingsPage.ContentDiscovery,
                    // Nothing while an add-on is still loading: that would be an answer that changes.
                    when {
                        values.sourceReady -> stringResource(Res.string.zset_value_ready)
                        values.sourceMissing -> stringResource(Res.string.zsetup_done_source_missing)
                        else -> null
                    },
                ),
                page(SettingsPage.Playback, setupAnswer(SetupStep.PlaybackMode, values)),
                if (AppFeaturePolicy.downloadsEnabled) page(SettingsPage.Downloads, setupAnswer(SetupStep.DownloadMode, values)) else null,
                page(SettingsPage.Language, setupAnswer(SetupStep.Language, values)),
                page(SettingsPage.Subtitles),
                page(SettingsPage.SkippingAndControls),
            ),
        ),
        ZMenuGroup(
            "z-look",
            stringResource(Res.string.zset_group_look),
            listOfNotNull(
                page(SettingsPage.Appearance, stringResource(values.selectedTheme.labelRes)),
                page(
                    SettingsPage.PosterCustomization,
                    stringResource(if (live.values.landscapeCards) Res.string.zset_value_wide else Res.string.zset_value_poster),
                ),
                page(SettingsPage.Homescreen),
                page(SettingsPage.MetaScreen),
                if (!television && zNavigationPageAvailable()) {
                    page(SettingsPage.Navigation, if (isIos) null else stringResource(live.values.navBarStyle.labelRes))
                } else null,
                if (!television && AppIconPlatform.isSupported) {
                    val icon by remember {
                        AppIconRepository.ensureLoaded()
                        AppIconRepository.state
                    }.collectAsStateWithLifecycle()
                    ZMenuEntry(
                        "app-icon",
                        stringResource(Res.string.zset_app_icon),
                        value = stringResource(icon.selected.labelResource),
                        onClick = actions.onAppIcon,
                    )
                } else null,
            ),
        ),
        ZMenuGroup(
            "z-you",
            stringResource(Res.string.zset_group_you),
            listOfNotNull(
                // ⚠ Always listed, in both states: it is the only way back into social once it is off.
                page(SettingsPage.Social, setupAnswer(SetupStep.Social, values)),
                if (!television && AppFeaturePolicy.notificationsEnabled) {
                    page(
                        SettingsPage.Notifications,
                        stringResource(if (live.values.episodeAlerts) Res.string.advanced_setup_on else Res.string.advanced_setup_off),
                    )
                } else null,
                page(SettingsPage.Integrations, zConnectedServices()),
                page(SettingsPage.Account, profiles.activeProfile?.name),
            ),
        ),
        ZMenuGroup(
            "z-app",
            stringResource(Res.string.zset_group_app),
            listOfNotNull(
                // iPhone builds that sign themselves: first, because when it matters the app is about to stop opening.
                if (signing != null) page(SettingsPage.KeepNuvioWorking, signedUntil) else null,
                page(SettingsPage.ThisDevice),
                actions.onRunSetupAgain?.let {
                    ZMenuEntry(
                        "setup-again",
                        stringResource(Res.string.zset_again),
                        line = stringResource(Res.string.zsettings_run_initial_setup_description),
                        onClick = it,
                    )
                },
                actions.onWhatsNew?.let {
                    ZMenuEntry(
                        "whats-new",
                        stringResource(Res.string.whats_new_title),
                        line = stringResource(Res.string.zset_whatsnew_line),
                        value = if (news) null else AppVersionPolicy.displayVersionName,
                        badge = news,
                        onClick = it,
                    )
                },
                ZMenuEntry(
                    "report",
                    stringResource(Res.string.report_title),
                    line = stringResource(Res.string.report_settings_description),
                    onClick = { ProblemReports.open(ReportOrigin.Settings) },
                ),
                page(SettingsPage.About),
            ),
        ),
        ZMenuGroup("z-advanced", null, listOf(page(SettingsPage.Advanced))),
    )
}

/** The first page as a phone shows it: a name and the current answer per row. */
internal fun LazyListScope.zSettingsRootContent(menu: List<ZMenuGroup>, open: (SettingsPage) -> Unit) {
    menu.forEach { group ->
        item(key = group.key) {
            val rows: @Composable ColumnScope.() -> Unit = {
                group.entries.forEach { entry ->
                    ZRootRow(entry.title, entry.value, badge = entry.badge) { entry.onClick?.invoke() ?: entry.page?.let(open) }
                }
            }
            if (group.title == null) {
                SettingsGroup(isTablet = false, content = rows)
            } else {
                SettingsSection(title = group.title, isTablet = false) { SettingsGroup(isTablet = false, content = rows) }
            }
        }
    }
    item(key = "z-footer") { ZSettingsFooter(isTablet = false) }
}

@Composable
private fun zConnectedServices(): String? {
    val trakt by remember { TraktAuthRepository.ensureLoaded(); TraktAuthRepository.isAuthenticated }.collectAsStateWithLifecycle()
    val simkl by remember { SimklAuthRepository.ensureLoaded(); SimklAuthRepository.isAuthenticated }.collectAsStateWithLifecycle()
    val mdbList by remember { MdbListTracker.ensureLoaded(); MdbListTracker.isAuthenticated }.collectAsStateWithLifecycle()
    return listOfNotNull(
        TrackingProviderId.TRAKT.displayName.takeIf { trakt },
        TrackingProviderId.SIMKL.displayName.takeIf { simkl },
        TrackingProviderId.MDBLIST.displayName.takeIf { mdbList },
    ).joinToString(", ").ifEmpty { null }
}

/** The list of app icons, over the page. */
@Composable
internal fun ZAppIconDialog(onDismiss: () -> Unit) {
    val icon by remember { AppIconRepository.state }.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    AppIconPicker(
        isTablet = false,
        state = icon,
        onSelected = { scope.launch { AppIconRepository.select(it) } },
        onDismiss = {
            AppIconRepository.clearFailure()
            onDismiss()
        },
    )
}

@Composable
private fun ZRootRow(
    title: String,
    value: String? = null,
    badge: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.nuvio.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, fontWeight = FontWeight.Medium)
        Text(
            value.orEmpty(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badge) ZNewBadge()
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted)
    }
}

@Composable
internal fun ZNewBadge() {
    val tokens = MaterialTheme.nuvio
    Surface(
        color = tokens.colors.accent,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.padding(horizontal = 6.dp),
    ) {
        Text(
            text = stringResource(Res.string.zsettings_new_badge),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.onAccent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

internal fun zNavigationDescription(): StringResource = when {
    isDesktop -> Res.string.zsettings_navigation_description_desktop
    isIos -> Res.string.zsettings_navigation_description_ios
    else -> Res.string.zsettings_navigation_description_android
}

// --- Navigation page -----------------------------------------------------------------------

/**
 * The navigation choices, gathered from Appearance → Display (plan §2): Android's floating bar
 * with its real preview, style and glow; desktop's sidebar or top bar and its style; iOS 26's
 * Liquid Glass tab bar - the row that was lost in the upstream convergence, restored here.
 */
internal fun LazyListScope.zNavigationSettingsContent(isTablet: Boolean) {
    item(key = "z-navigation") {
        val navBarStyle by remember {
            ThemeSettingsRepository.ensureLoaded()
            ThemeSettingsRepository.navBarStyle
        }.collectAsStateWithLifecycle()
        val glowEnabled by ThemeSettingsRepository.navBarGlowEnabled.collectAsStateWithLifecycle()
        val liquidGlass by ThemeSettingsRepository.liquidGlassNativeTabBarEnabled.collectAsStateWithLifecycle()
        val desktopLayout by ThemeSettingsRepository.desktopNavigationLayout.collectAsStateWithLifecycle()

        SettingsSection(title = stringResource(Res.string.zsettings_navigation).uppercase(), isTablet = isTablet) {
            SettingsGroup(isTablet = isTablet) {
                when {
                    isIos -> {
                        if (isLiquidGlassNativeTabBarSupported()) {
                            SettingsSwitchRow(
                                title = stringResource(Res.string.settings_appearance_liquid_glass),
                                description = stringResource(Res.string.settings_appearance_liquid_glass_description),
                                checked = liquidGlass,
                                isTablet = isTablet,
                                onCheckedChange = ThemeSettingsRepository::setLiquidGlassNativeTabBar,
                            )
                        }
                    }
                    isDesktop -> {
                        if (isTablet) {
                            ZChoiceRow(
                                title = stringResource(Res.string.settings_appearance_desktop_navigation),
                                description = stringResource(Res.string.advanced_setup_desktop_nav_detail),
                                isTablet = isTablet,
                                segments = DesktopNavigationLayout.entries.map { NuvioSegment(stringResource(it.labelRes), it) },
                                selected = desktopLayout,
                                onSelected = ThemeSettingsRepository::setDesktopNavigationLayout,
                            )
                            SettingsGroupDivider(isTablet = isTablet)
                        }
                        val sidebar = isTablet && desktopLayout == DesktopNavigationLayout.Sidebar
                        ZChoiceRow(
                            title = stringResource(
                                if (sidebar) Res.string.settings_appearance_sidebar_style else Res.string.settings_appearance_top_bar_style,
                            ),
                            description = stringResource(Res.string.zsettings_navigation_style_desktop),
                            isTablet = isTablet,
                            segments = listOf(NavBarStyle.ADAPTIVE, NavBarStyle.EXPANDED, NavBarStyle.COMPACT)
                                .map { NuvioSegment(stringResource(it.labelRes), it) },
                            selected = navBarStyle,
                            onSelected = ThemeSettingsRepository::setNavBarStyle,
                        )
                    }
                    else -> {
                        // A phone-class tablet always uses the compact floating bar; the preview
                        // shows that and the style choice is not offered - the sheet's rule.
                        val effectiveStyle = if (isTablet) NavBarStyle.COMPACT else navBarStyle
                        Column(Modifier.padding(vertical = 8.dp)) {
                            NavigationBarPreview(effectiveStyle, isTablet, glowEnabled)
                        }
                        if (!isTablet) {
                            SettingsGroupDivider(isTablet = isTablet)
                            ZChoiceRow(
                                title = stringResource(Res.string.settings_appearance_nav_bar_style),
                                description = stringResource(Res.string.zsettings_navigation_style_android),
                                isTablet = isTablet,
                                segments = NavBarStyle.entries.map { NuvioSegment(stringResource(it.labelRes), it) },
                                selected = navBarStyle,
                                onSelected = ThemeSettingsRepository::setNavBarStyle,
                            )
                        }
                        if (floatingNavigationGlowSupported && effectiveStyle != NavBarStyle.CLASSIC) {
                            SettingsGroupDivider(isTablet = isTablet)
                            SettingsSwitchRow(
                                title = stringResource(Res.string.settings_nav_bar_glow),
                                description = stringResource(Res.string.settings_nav_bar_glow_description),
                                checked = glowEnabled,
                                isTablet = isTablet,
                                onCheckedChange = ThemeSettingsRepository::setNavBarGlowEnabled,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A titled one-row choice. Z's own rather than upstream's `SettingsChipRow`, which exists in the
 * mobile repository only: this file is byte-identical in both, so it draws with the shared
 * `NuvioSegmentedChoice` the setup flows already use.
 */
@Composable
private fun <T> ZChoiceRow(
    title: String,
    description: String,
    isTablet: Boolean,
    segments: List<NuvioSegment<T>>,
    selected: T,
    onSelected: (T) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = if (isTablet) 16.dp else 14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textMuted,
        )
        Spacer(Modifier.height(10.dp))
        NuvioSegmentedChoice(
            segments = segments,
            selected = selected,
            onSelected = onSelected,
            compact = segments.size > 3,
        )
    }
}

// --- About page ----------------------------------------------------------------------------

/**
 * About (plan §1): what used to be the root's About section, minus the rows that moved to Setup &
 * about. Supporters, privacy, licenses, updates and the debug test banner, then the version.
 */
internal fun LazyListScope.zAboutSettingsContent(
    isTablet: Boolean,
    onSupportersContributorsClick: () -> Unit,
    onLicensesAttributionsClick: () -> Unit,
    onCheckForUpdatesClick: (() -> Unit)?,
    onTestUpdateBannerClick: (() -> Unit)?,
    showSupportersContributorsPage: Boolean,
) {
    item(key = "z-about-search") { SettingsGroup(isTablet = isTablet) { ZRecentSearchesRow() } }
    item(key = "z-about") {
        val uriHandler = LocalUriHandler.current
        SettingsSection(title = stringResource(Res.string.compose_settings_root_about_section), isTablet = isTablet) {
            SettingsGroup(isTablet = isTablet) {
                if (showSupportersContributorsPage) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_page_supporters_contributors),
                        description = stringResource(Res.string.about_supporters_contributors_subtitle),
                        icon = Icons.Rounded.Favorite,
                        isTablet = isTablet,
                        onClick = onSupportersContributorsClick,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                }
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_privacy_policy),
                    description = stringResource(Res.string.compose_settings_root_privacy_policy_description),
                    icon = Icons.Rounded.Policy,
                    isTablet = isTablet,
                    onClick = { uriHandler.openUri(ZPrivacyPolicyUrl) },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_licenses_attributions),
                    description = stringResource(Res.string.about_licenses_attributions_subtitle),
                    icon = Icons.Rounded.Info,
                    isTablet = isTablet,
                    onClick = onLicensesAttributionsClick,
                )
                if (onCheckForUpdatesClick != null) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_root_check_updates_title),
                        description = stringResource(Res.string.compose_settings_root_check_updates_description),
                        icon = Icons.Rounded.CloudDownload,
                        isTablet = isTablet,
                        onClick = onCheckForUpdatesClick,
                    )
                }
                if (onTestUpdateBannerClick != null) {
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = stringResource(Res.string.updates_debug_test_title),
                        description = stringResource(Res.string.updates_debug_test_description),
                        icon = Icons.Rounded.BugReport,
                        isTablet = isTablet,
                        onClick = onTestUpdateBannerClick,
                    )
                }
            }
        }
    }
    item(key = "z-about-footer") { ZSettingsFooter(isTablet = isTablet) }
}

/** Upstream's privacy policy link (private to `SettingsRootPage.kt`, so repeated here). */
private const val ZPrivacyPolicyUrl = "https://nuvio.tv/privacy-policy"

/** The wordmark and version lines upstream's root ends with, unchanged. */
@Composable
private fun ZSettingsFooter(isTablet: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = if (isTablet) 20.dp else 16.dp),
    ) {
        MemberBrandWordmark(
            height = if (isTablet) 30.dp else 26.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(if (isTablet) 10.dp else 8.dp))
        listOfNotNull(
            stringResource(Res.string.compose_about_made_with),
            stringResource(
                Res.string.compose_about_version_format,
                AppVersionPolicy.displayVersionName,
                AppVersionPolicy.displayVersionCode,
            ),
            NuvioZVersion.vanillaBaseVersion(AppVersionPolicy.displayVersionName)?.let {
                stringResource(Res.string.compose_about_based_on_version_format, it)
            },
        ).forEach { line ->
            Text(
                text = line,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
