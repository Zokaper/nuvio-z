package com.nuvio.app.features.streams

import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.usenet.UsenetRepository

/**
 * Nuvio Z: there is no source of any kind, so no title can play and the way on is to set one up. An add-on
 * that is switched off, or that has not said yet what it offers, counts as one: then something else is wrong.
 */
internal fun isNothingSetUp(): Boolean =
    noAddonPlays(AddonRepository.uiState.value.addons) &&
        !(AppFeaturePolicy.pluginsEnabled && PluginRepository.uiState.value.scrapers.isNotEmpty()) &&
        ServerRepository.uiState.value.connections.isEmpty() &&
        !UsenetRepository.uiState.value.sources.enabled

internal fun noAddonPlays(addons: List<ManagedAddon>): Boolean =
    addons.all { addon -> addon.manifest?.resources?.none { it.name == "stream" } == true }
