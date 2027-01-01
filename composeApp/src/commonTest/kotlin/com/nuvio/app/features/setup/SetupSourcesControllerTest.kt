package com.nuvio.app.features.setup

import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonManifest
import com.nuvio.app.features.addons.AddonResource
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.addons.RawHttpResponse
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Sources page's behaviour, and the source's languages following the Language page. */
class SetupSourcesControllerTest {
    private val recovery = AioStreamsRecovery(configureUrl = "https://x/configure", uuid = "id", password = "secret")
    private val installed = mutableListOf<ManagedAddon>()
    private val languageChanges = mutableListOf<Pair<SourceLanguages, SourceLanguages>>()
    private var changeWorks = true

    private fun manifest(name: String, resource: String) = AddonManifest(
        id = name,
        name = name,
        description = "",
        version = "1",
        resources = listOf(AddonResource(resource, listOf("movie"))),
        types = listOf("movie"),
        transportUrl = "https://x",
    )

    private fun controller(resource: String = "stream") = SetupSourcesController(
        createConfig = { AioStreamsConfigResult.Created(manifestUrl = "https://x/stremio/id/p/manifest.json", addonName = "Source", recovery = recovery) },
        install = { url ->
            val manifest = manifest("Source", resource)
            installed += ManagedAddon(manifestUrl = url, manifest = manifest)
            AddAddonResult.Success(manifest)
        },
        remove = { url -> installed.removeAll { it.manifestUrl == url } },
        installedAddons = { installed },
        rememberCredentials = { _, _ -> },
        changeLanguages = { _, from, to ->
            languageChanges += from to to
            changeWorks
        },
        instanceBaseUrl = "https://x",
    )

    @Test
    fun aKeySetsTheSourceUpAndReturnsToThePagesStart() = runBlocking {
        val controller = controller()
        controller.choose(SetupSourcesMode.SharedKey)
        controller.setTorBoxApiKey("key")
        controller.setUpRecommended()
        val state = controller.state.value
        assertEquals(SetupSourcesMode.Choice, state.mode)
        assertEquals("Source", state.configuredName)
        assertEquals("", state.torBoxApiKey)
    }

    @Test
    fun theSourceFollowsTheLanguagePageOnceEach() = runBlocking {
        val english = SourceLanguages("en", "en")
        val french = SourceLanguages("fr", "fr")
        val controller = controller()
        controller.setLanguages(english)
        // Nothing made yet: nothing to change.
        controller.applyLanguages(french)
        assertTrue(languageChanges.isEmpty())

        controller.setLanguages(english)
        controller.setTorBoxApiKey("key")
        controller.setUpRecommended()
        controller.applyLanguages(english)
        assertTrue(languageChanges.isEmpty())
        // One that failed is tried again from what the source really has; one that worked is not repeated.
        changeWorks = false
        controller.applyLanguages(french)
        changeWorks = true
        controller.applyLanguages(french)
        controller.applyLanguages(french)
        assertEquals(listOf(english to french, english to french), languageChanges)
    }

    @Test
    fun anAddonThatPlaysNothingIsNotASource() = runBlocking {
        val controller = controller(resource = "catalog")
        controller.choose(SetupSourcesMode.Manual)
        controller.setManualUrl("https://x/catalog/manifest.json")
        controller.installManual("empty", "%1\$s plays nothing")
        val state = controller.state.value
        assertNull(state.configuredName)
        assertEquals("Source plays nothing", state.manualError)
        assertEquals(SetupSourcesMode.Manual, state.mode)
    }

    @Test
    fun leavingThePageKeepsNothingSecret() = runBlocking {
        val controller = controller()
        controller.setTorBoxApiKey("key")
        controller.setUpRecommended()
        assertNotNull(controller.state.value.recovery)
        controller.choose(SetupSourcesMode.SharedKey)
        controller.setTorBoxApiKey("another")
        controller.leavePage()
        val state = controller.state.value
        assertEquals("", state.torBoxApiKey)
        assertNull(state.recovery)
        assertEquals(SetupSourcesMode.Choice, state.mode)
        assertFalse("another" in state.toString())
    }

    @Test
    fun onlyTheLanguageNamesChangeInTheSource() = runBlocking {
        val sent = mutableListOf<Triple<String, Map<String, String>, String>>()
        val setup = AioStreamsRecommendedSetup(
            instanceBaseUrl = "https://x",
            http = { method, url, headers, body ->
                sent += Triple("$method $url", headers, body)
                val answer = """{"success":true,"data":{"userData":{"keep":{"a":1},
                    "preferredLanguages":["English","Original","Dubbed"],"preferredSubtitles":["English"]}}}"""
                RawHttpResponse(200, "OK", url, answer, emptyMap())
            },
        )
        assertTrue(setup.changeLanguages(recovery, SourceLanguages("en", "en"), SourceLanguages("fr", "en")))
        assertEquals(listOf("GET https://x/api/v1/user?raw=true", "PUT https://x/api/v1/user"), sent.map { it.first })
        // "id:secret"
        sent.forEach { assertEquals("Basic aWQ6c2VjcmV0", it.second["Authorization"]) }
        assertEquals(
            Json.parseToJsonElement(
                """{"keep":{"a":1},"preferredLanguages":["French","Original","Dubbed"],"preferredSubtitles":["English"]}""",
            ),
            Json.parseToJsonElement(sent[1].third).jsonObject["config"],
        )
    }
}
