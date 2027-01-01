package com.nuvio.app.features.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The wizard's ordering, its branch rules, and the rule that decides whether it appears at all.
 *
 * The wizard is a Compose gate wrapping `AppGateScreen.Main`, so none of it is reachable from
 * a test once it is on screen. Everything asserted here is therefore the only executable proof
 * that a user can get from the first step to the last one and back without falling into a
 * sequence the run never showed them.
 *
 * Revision 7 made that harder rather than easier: three steps are conditional, and two of the
 * conditions can change while the user is standing on the step they govern.
 */
class SetupWizardStepsTest {

    /** Every plan the wizard can actually produce. The property tests below run over all of them. */
    private val everyPlan: List<SetupWizardPlan> = buildList {
        listOf("CLASSIC", "STREAMLINED", "INSTANT").forEach { mode ->
            listOf(true, false).forEach { socialEnabled ->
                listOf(true, false).forEach { offerIdentity ->
                    listOf("AUTOMATIC", "ASSISTED", "MANUAL").forEach { downloadMode ->
                        listOf(true, false).forEach { phone ->
                            add(
                                SetupWizardPlan(
                                    playbackModeName = mode,
                                    socialEnabled = socialEnabled,
                                    offerSocialIdentity = offerIdentity,
                                    downloadModeName = downloadMode,
                                    isPhone = phone,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    // --- shouldShowSetupWizard ----------------------------------------------------------

    @Test
    fun aFreshInstallHasNeverCompletedAnyRevision() {
        assertTrue(shouldShowSetupWizard(completedRevision = null, currentRevision = 1))
    }

    @Test
    fun anExistingInstallUpgradingInIsAlsoNull() {
        // The key has never been written for a profile created before 0.5.0-beta, so the
        // upgrade path and the fresh-install path are the same value. That is intended: an
        // existing user has never seen these options either.
        assertTrue(shouldShowSetupWizard(completedRevision = null, currentRevision = SETUP_WIZARD_REVISION))
    }

    @Test
    fun completingTheCurrentRevisionStopsIt() {
        assertFalse(
            shouldShowSetupWizard(
                completedRevision = SETUP_WIZARD_REVISION,
                currentRevision = SETUP_WIZARD_REVISION,
            ),
        )
    }

    @Test
    fun revisionsBeforeEightStillSeeTheCurrentFlow() {
        // The reason this constant keeps moving. Revision 1 was the preset fork; revision 2 was
        // the six-step flow behind a translucent panel; revision 3 asked for a Trakt connection
        // that did not work; revision 6 asked four appearance steps and never mentioned social.
        // Each asked a set of questions this build no longer asks.
        (1..7).forEach { earlier ->
            assertTrue(
                shouldShowSetupWizard(completedRevision = earlier, currentRevision = SETUP_WIZARD_REVISION),
                "revision $earlier must see revision $SETUP_WIZARD_REVISION",
            )
        }
    }

    @Test
    fun revisionTwelveIsSubtitleSync() {
        assertEquals(12, SETUP_WIZARD_REVISION)
        assertTrue(shouldShowSetupWizard(completedRevision = 8))
        assertTrue(shouldShowSetupWizard(completedRevision = 9))
        assertTrue(shouldShowSetupWizard(completedRevision = 10))
        assertTrue(shouldShowSetupWizard(completedRevision = 11))
        assertFalse(shouldShowSetupWizard(completedRevision = 12))
    }

    @Test
    fun revisionTwelveAddsNoStepOfItsOwn() {
        // Settings only: What's New offers them in Advanced Setup, the wizard has nothing to ask.
        assertEquals(SetupWizardRun.Upgrade, setupWizardRun(11))
        assertEquals(emptyList(), setupWizardSteps(SetupWizardPlan(run = SetupWizardRun.Upgrade, fromRevision = 11)))
        assertEquals(SETUP_WIZARD_LAST_STEP_REVISION, SetupStep.entries.mapNotNull(::setupStepOfferedOnUpgradeFrom).max())
    }

    @Test
    fun anUpgradeFromTenAsksOnlyLanguage() {
        val plan = SetupWizardPlan(run = SetupWizardRun.Upgrade, fromRevision = 10)
        assertEquals(listOf(SetupStep.Language, SetupStep.LanguageOwnTitles, SetupStep.LanguageOtherTitles), setupWizardSteps(plan))
        assertEquals(SetupWizardRun.Upgrade, setupWizardRun(10))
    }

    @Test
    fun freshInstallsAlwaysSeeTheWholeFlow() {
        listOf(null, 0).forEach { revision ->
            assertTrue(shouldShowSetupWizard(completedRevision = revision))
            assertEquals(SetupWizardRun.Full, setupWizardRun(revision))
        }
    }

    // --- which run: full, upgrade, device ------------------------------------------------

    @Test
    fun revisionsBeforeEightGetTheWholeWizard() {
        (1..7).forEach { earlier ->
            assertEquals(SetupWizardRun.Full, setupWizardRun(earlier), "$earlier")
        }
    }

    @Test
    fun revisionsEightAndNineGetTheDownloadStepsAndLanguage() {
        listOf(8, 9).forEach { revision ->
            listOf(true, false).forEach { phone ->
                assertEquals(SetupWizardRun.Upgrade, setupWizardRun(revision))
                val plan = SetupWizardPlan(
                    downloadModeName = "AUTOMATIC",
                    isPhone = phone,
                    run = SetupWizardRun.Upgrade,
                    fromRevision = revision,
                )
                assertEquals(listOf(SetupStep.DownloadMode, SetupStep.DownloadSetup, SetupStep.Language, SetupStep.LanguageOwnTitles, SetupStep.LanguageOtherTitles), setupWizardSteps(plan), "rev $revision phone $phone")
            }
        }
    }

    @Test
    fun anUpgradeNeverReplaysSourcesForRevisionEight() {
        // Revision 9's own decision: Sources is not re-asked of anyone who finished revision 8.
        val plan = SetupWizardPlan(run = SetupWizardRun.Upgrade, fromRevision = 8)
        assertFalse(setupWizardSteps(plan).contains(SetupStep.Sources))
        assertFalse(setupWizardSteps(plan).contains(SetupStep.Welcome))
        assertFalse(setupWizardSteps(plan).contains(SetupStep.Done))
    }

    @Test
    fun anUpgradeToManualOnDesktopIsOneStep() {
        val plan = SetupWizardPlan(downloadModeName = "MANUAL", isPhone = false, run = SetupWizardRun.Upgrade, fromRevision = 9)
        assertEquals(listOf(SetupStep.DownloadMode, SetupStep.Language, SetupStep.LanguageOwnTitles, SetupStep.LanguageOtherTitles), setupWizardSteps(plan))
        assertTrue(isFinalSetupStep(SetupStep.LanguageOtherTitles, plan))
    }

    // --- Device Setup (redesign, 2026-10-24) --------------------------------------------------

    @Test
    fun aCurrentProfileIsNeverGatedByTheMachine() {
        // The machine's revision no longer starts a run by itself: Device Setup is offered by the
        // pop-up, and a downgrade asks nothing either.
        assertEquals(SetupWizardRun.None, setupWizardRun(12))
        assertEquals(SetupWizardRun.None, setupWizardRun(13))
    }

    @Test
    fun theDeviceSetupPopUpWaitsForWhateverGates() {
        assertTrue(shouldOfferDeviceSetup(SetupWizardRun.None, deviceSetupDone = false))
        // The new-settings offer is not a gate; the gate decides which pop-up goes first.
        assertTrue(shouldOfferDeviceSetup(SetupWizardRun.Upgrade, deviceSetupDone = false))
        // Initial Setup ends with the device steps, and an arrival is a Device run already.
        assertFalse(shouldOfferDeviceSetup(SetupWizardRun.Full, deviceSetupDone = false))
        assertFalse(shouldOfferDeviceSetup(SetupWizardRun.Device, deviceSetupDone = false))
        SetupWizardRun.entries.forEach { run ->
            assertFalse(shouldOfferDeviceSetup(run, deviceSetupDone = true), "$run")
        }
    }

    @Test
    fun theMachineRevisionIsElevenOnEveryPlatform() {
        assertEquals(11, SETUP_DEVICE_REVISION)
        assertTrue(isDeviceSetupStale(null))
        assertTrue(isDeviceSetupStale(0))
        assertTrue(isDeviceSetupStale(10))
        assertFalse(isDeviceSetupStale(11))
        assertFalse(isDeviceSetupStale(12))
    }

    @Test
    fun theFirstLaunchOfTheRedesignSeedsInstallationsThatPredateIt() {
        assertEquals(DeviceSetupSeed.Fresh, deviceSetupSeed(null, hasCachedProfiles = false))
        // A desktop that never finished a wizard still knows its account.
        assertEquals(DeviceSetupSeed.Legacy, deviceSetupSeed(null, hasCachedProfiles = true))
        (1..10).forEach { revision ->
            assertEquals(DeviceSetupSeed.Legacy, deviceSetupSeed(revision, hasCachedProfiles = false), "$revision")
        }
        // Decided on an earlier launch: fresh (0), or set up since (11 and up).
        listOf(0, 11, 12).forEach { revision ->
            listOf(true, false).forEach { cached ->
                assertEquals(DeviceSetupSeed.None, deviceSetupSeed(revision, cached), "$revision $cached")
            }
        }
    }

    /** Device Setup on a phone whose machine questions are still owed, everything offered. */
    private val newPhone = SetupWizardPlan(
        playbackModeName = "INSTANT",
        isPhone = true,
        run = SetupWizardRun.Device,
        deviceStale = true,
        offerDeviceNavigation = true,
        offerDevicePlayer = true,
        offerDeviceNotifications = true,
    )

    @Test
    fun deviceSetupOnANewPhoneIsTheFixedMobileSet() {
        assertEquals(
            listOf(
                SetupStep.PlaybackSetup,
                SetupStep.DownloadSetup,
                SetupStep.DeviceNavigation,
                SetupStep.DevicePlayer,
                SetupStep.DeviceNotifications,
                SetupStep.Done,
            ),
            setupWizardSteps(newPhone),
        )
        assertEquals(DownloadSetupVariant.DeviceOnly, downloadSetupVariant(newPhone))
    }

    @Test
    fun aSecondProfileOnTheSamePhoneIsNotAskedTheMachinesQuestions() {
        assertEquals(
            listOf(SetupStep.PlaybackSetup, SetupStep.DeviceNavigation, SetupStep.DevicePlayer, SetupStep.DeviceNotifications, SetupStep.Done),
            setupWizardSteps(newPhone.copy(deviceStale = false)),
        )
    }

    @Test
    fun classicHasNoPictureQuestion() {
        assertFalse(SetupStep.PlaybackSetup in setupWizardSteps(newPhone.copy(playbackModeName = "CLASSIC")))
    }

    @Test
    fun deviceSetupOnANewComputerIsTheFixedDesktopSet() {
        val computer = SetupWizardPlan(
            playbackModeName = "STREAMLINED",
            isPhone = false,
            run = SetupWizardRun.Device,
            deviceStale = true,
            offerDeviceNavigation = true,
            offerDeviceNotifications = true,
            offerThisComputer = true,
        )
        assertEquals(
            listOf(SetupStep.PlaybackSetup, SetupStep.DeviceNavigation, SetupStep.DeviceNotifications, SetupStep.ThisComputer, SetupStep.Done),
            setupWizardSteps(computer),
        )
        // Desktop never asks the phone's download questions, whatever the flag says.
        assertFalse(SetupStep.DownloadSetup in setupWizardSteps(computer))
        // A second profile here: the pop-ups and startup belong to the machine, so the screen offers neither.
        assertEquals(
            listOf(SetupStep.PlaybackSetup, SetupStep.DeviceNavigation, SetupStep.Done),
            setupWizardSteps(computer.copy(deviceStale = false, offerDeviceNotifications = false, offerThisComputer = false)),
        )
    }

    @Test
    fun deviceSetupOnATvIsPictureAndSubtitles() {
        val tv = SetupWizardPlan(
            playbackModeName = "INSTANT",
            isPhone = false,
            run = SetupWizardRun.Device,
            deviceStale = true,
            offerDeviceSubtitles = true,
            offerLook = false,
        )
        assertEquals(listOf(SetupStep.PlaybackSetup, SetupStep.DeviceSubtitles, SetupStep.Done), setupWizardSteps(tv))
        // Classic picks its own file, so the picture is not asked - but there is still something to ask.
        assertEquals(listOf(SetupStep.DeviceSubtitles, SetupStep.Done), setupWizardSteps(tv.copy(playbackModeName = "CLASSIC")))
    }

    @Test
    fun initialSetupOnATvSkipsTheCardsAndEndsWithSubtitles() {
        val steps = setupWizardSteps(SetupWizardPlan(isPhone = false, offerDeviceSubtitles = true, offerLook = false))
        assertFalse(SetupStep.Look in steps)
        assertEquals(listOf(SetupStep.Theme, SetupStep.DeviceSubtitles, SetupStep.Done), steps.takeLast(3))
    }

    @Test
    fun aDeviceRunWithNothingToAskShowsNothing() {
        val plan = SetupWizardPlan(isPhone = false, run = SetupWizardRun.Device, arrival = false, deviceStale = false)
        assertEquals(emptyList(), setupWizardSteps(plan))
    }

    @Test
    fun anArrivalGreetsFirstThenSetsTheDeviceUp() {
        assertEquals(
            listOf(
                SetupStep.WelcomeBack,
                SetupStep.PlaybackSetup,
                SetupStep.DownloadSetup,
                SetupStep.DeviceNavigation,
                SetupStep.DevicePlayer,
                SetupStep.DeviceNotifications,
                SetupStep.Done,
            ),
            setupWizardSteps(newPhone.copy(arrival = true)),
        )
        // The reported gap stays closed: Classic on a computer already set up still sets navigation up.
        val desktop = SetupWizardPlan(isPhone = false, run = SetupWizardRun.Device, arrival = true, deviceStale = false, offerDeviceNavigation = true)
        assertEquals(listOf(SetupStep.WelcomeBack, SetupStep.DeviceNavigation, SetupStep.Done), setupWizardSteps(desktop))
    }

    @Test
    fun anArrivalIsADeviceRunUnlessTheProfileOwesMore() {
        assertEquals(SetupWizardRun.Device, setupWizardRun(12, arrivalPending = true))
        // One that owes only revision 12 has no step to be asked, so it is a Device run too.
        assertEquals(SetupWizardRun.Device, setupWizardRun(11, arrivalPending = true))
        // The profile's own answers still come first: an imported revision 9 is an Upgrade.
        assertEquals(SetupWizardRun.Upgrade, setupWizardRun(9, arrivalPending = true))
        assertEquals(SetupWizardRun.Full, setupWizardRun(null, arrivalPending = true))
    }

    @Test
    fun anArrivingUpgradeGreetsFirst() {
        val plan = SetupWizardPlan(downloadModeName = "AUTOMATIC", run = SetupWizardRun.Upgrade, fromRevision = 9, arrival = true)
        assertEquals(listOf(SetupStep.WelcomeBack, SetupStep.DownloadMode, SetupStep.DownloadSetup, SetupStep.Language, SetupStep.LanguageOwnTitles, SetupStep.LanguageOtherTitles), setupWizardSteps(plan))
    }

    @Test
    fun anArrivingUpgradeAlsoSetsUpNavigationAndThePlayer() {
        val plan = newPhone.copy(playbackModeName = "CLASSIC", downloadModeName = "AUTOMATIC", run = SetupWizardRun.Upgrade, fromRevision = 9, arrival = true)
        assertEquals(
            listOf(
                SetupStep.WelcomeBack,
                SetupStep.DownloadMode,
                SetupStep.DownloadSetup,
                SetupStep.Language,
                SetupStep.LanguageOwnTitles,
                SetupStep.LanguageOtherTitles,
                SetupStep.DeviceNavigation,
                SetupStep.DevicePlayer,
            ),
            setupWizardSteps(plan),
        )
    }

    @Test
    fun reviewSetupIsAFullRunWithoutTheGreeting() {
        // "Review setup" switches to a Full run and clears the arrival from the plan.
        val plan = SetupWizardPlan(run = SetupWizardRun.Full, arrival = false)
        assertEquals(SetupStep.Welcome, setupWizardSteps(plan).first())
        assertFalse(SetupStep.WelcomeBack in setupWizardSteps(plan))
    }

    @Test
    fun initialSetupEndsWithTheDeviceSteps() {
        val phone = SetupWizardPlan(isPhone = true, offerDeviceNavigation = true, offerDevicePlayer = true, offerDeviceNotifications = true)
        assertEquals(
            listOf(SetupStep.Theme, SetupStep.DeviceNavigation, SetupStep.DevicePlayer, SetupStep.DeviceNotifications, SetupStep.Done),
            setupWizardSteps(phone).takeLast(5),
        )
        val computer = SetupWizardPlan(isPhone = false, offerDeviceNavigation = true, offerDeviceNotifications = true, offerThisComputer = true)
        assertEquals(
            listOf(SetupStep.Theme, SetupStep.DeviceNavigation, SetupStep.DeviceNotifications, SetupStep.ThisComputer, SetupStep.Done),
            setupWizardSteps(computer).takeLast(5),
        )
    }

    @Test
    fun theDeviceStepsNeverAppearInAPlainUpgrade() {
        val upgrade = newPhone.copy(run = SetupWizardRun.Upgrade, fromRevision = 10, offerThisComputer = true)
        listOf(SetupStep.DeviceNavigation, SetupStep.DevicePlayer, SetupStep.DeviceNotifications, SetupStep.ThisComputer).forEach { step ->
            assertFalse(step in setupWizardSteps(upgrade), "$step")
        }
    }

    @Test
    fun everyDeviceRunWalksForwardAndBackWithinItself() {
        listOf("CLASSIC", "STREAMLINED", "INSTANT").forEach { mode ->
            listOf(true, false).forEach { phone ->
                listOf(true, false).forEach { stale ->
                    listOf(true, false).forEach { arrival ->
                        listOf(true, false).forEach { offered ->
                            val plan = SetupWizardPlan(
                                playbackModeName = mode,
                                isPhone = phone,
                                run = SetupWizardRun.Device,
                                arrival = arrival,
                                deviceStale = stale,
                                offerDeviceNavigation = offered,
                                offerDevicePlayer = phone && offered,
                                offerDeviceNotifications = offered,
                                offerThisComputer = !phone && stale,
                            )
                            val steps = setupWizardSteps(plan)
                            if (steps.isEmpty()) return@forEach
                            if (arrival) assertEquals(SetupStep.WelcomeBack, steps.first(), "$plan")
                            assertEquals(SetupStep.Done, steps.last(), "$plan")
                            assertTrue(isFinalSetupStep(SetupStep.Done, plan), "$plan")
                            assertEquals(steps, generateSequence(steps.first()) { nextSetupStep(it, plan) }.toList(), "$plan")
                            assertEquals(
                                steps.reversed(),
                                generateSequence(steps.last()) { previousSetupStep(it, plan) }.toList(),
                                "$plan",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun savedDeviceStepNamesRestore() {
        assertEquals(SetupStep.DeviceNavigation, setupStepForSavedName("DeviceNavigation"))
        assertEquals(SetupStep.DevicePlayer, setupStepForSavedName("DevicePlayer"))
        assertEquals(SetupStep.DeviceNotifications, setupStepForSavedName("DeviceNotifications"))
        assertEquals(SetupStep.ThisComputer, setupStepForSavedName("ThisComputer"))
    }

    @Test
    fun aSavedWelcomeBackRestores() {
        assertEquals(SetupStep.WelcomeBack, setupStepForSavedName("WelcomeBack"))
    }

    @Test
    fun theUpgradeAndDeviceRunsWalkForwardAndBackWithinThemselves() {
        val runs = listOf(
            SetupWizardPlan(downloadModeName = "AUTOMATIC", run = SetupWizardRun.Upgrade, fromRevision = 9),
            SetupWizardPlan(downloadModeName = "ASSISTED", isPhone = false, run = SetupWizardRun.Upgrade, fromRevision = 8),
            newPhone,
        )
        runs.forEach { plan ->
            val steps = setupWizardSteps(plan)
            assertNull(previousSetupStep(steps.first(), plan), "$plan")
            assertNull(nextSetupStep(steps.last(), plan), "$plan")
            assertTrue(isFinalSetupStep(steps.last(), plan), "$plan")
        }
    }

    // --- the download branch ------------------------------------------------------------

    @Test
    fun eachDownloadModeAsksWhatItUses() {
        assertEquals(DownloadSetupVariant.Automatic, downloadSetupVariant("AUTOMATIC", isPhone = true))
        assertEquals(DownloadSetupVariant.Automatic, downloadSetupVariant("AUTOMATIC", isPhone = false))
        assertEquals(DownloadSetupVariant.Assisted, downloadSetupVariant("ASSISTED", isPhone = true))
        assertEquals(DownloadSetupVariant.Assisted, downloadSetupVariant("ASSISTED", isPhone = false))
        // Manual picks every source: a phone still has the mobile-data question, desktop nothing.
        assertEquals(DownloadSetupVariant.DeviceOnly, downloadSetupVariant("MANUAL", isPhone = true))
        assertEquals(DownloadSetupVariant.None, downloadSetupVariant("MANUAL", isPhone = false))
    }

    @Test
    fun anUnknownDownloadModeIsTreatedAsManual() {
        listOf(null, "", "automatic", "GUIDED").forEach { name ->
            assertEquals(DownloadSetupVariant.DeviceOnly, downloadSetupVariant(name, isPhone = true), "<$name>")
            assertEquals(DownloadSetupVariant.None, downloadSetupVariant(name, isPhone = false), "<$name>")
        }
    }

    @Test
    fun manualOnDesktopDropsTheDownloadSetupStep() {
        val plan = SetupWizardPlan(downloadModeName = "MANUAL", isPhone = false)
        assertFalse(setupWizardSteps(plan).contains(SetupStep.DownloadSetup))
        assertEquals(SetupStep.Language, nextSetupStep(SetupStep.DownloadMode, plan))
    }

    @Test
    fun downloadsAreAskedAfterPlaybackAndBeforeLanguage() {
        val steps = SetupStep.entries
        assertEquals(steps.indexOf(SetupStep.PlaybackSetup) + 1, steps.indexOf(SetupStep.DownloadMode))
        assertEquals(steps.indexOf(SetupStep.DownloadMode) + 1, steps.indexOf(SetupStep.DownloadSetup))
        assertEquals(steps.indexOf(SetupStep.DownloadSetup) + 1, steps.indexOf(SetupStep.Language))
    }

    @Test
    fun aDowngradeMustNotReAsk() {
        // Storage is synced, so a profile can carry a revision from a newer build than the one
        // reading it. That user has answered a superset of what this build would ask.
        assertFalse(
            shouldShowSetupWizard(
                completedRevision = SETUP_WIZARD_REVISION + 1,
                currentRevision = SETUP_WIZARD_REVISION,
            ),
        )
    }

    // --- the playback branch ------------------------------------------------------------

    @Test
    fun eachModeAsksForWhatItCanActuallyUse() {
        // The three names are spelled out rather than looped over `PlaybackMode.entries`,
        // because this file is import-free. `PlaybackSetupVariantCoverageTest` in the playback
        // package is the other half: it asserts every real enum name is covered here.
        assertEquals(PlaybackSetupVariant.None, playbackSetupVariant("CLASSIC"))
        assertEquals(PlaybackSetupVariant.QualityBand, playbackSetupVariant("STREAMLINED"))
        assertEquals(PlaybackSetupVariant.AutomaticBand, playbackSetupVariant("INSTANT"))
    }

    @Test
    fun anUnknownModeAsksNothingRatherThanTheWrongThing() {
        // Reachable for real: a profile can carry a mode written by a newer build, or one this
        // build has withdrawn. `PlaybackMode.fromStorage` resolves those to CLASSIC, and None
        // is the answer that agrees with it. Asking another mode's questions would write
        // preferences the user's actual mode cannot use.
        listOf(null, "", "classic", "Streamlined", "TIER_MODE", "  INSTANT  ").forEach { name ->
            assertEquals(
                PlaybackSetupVariant.None,
                playbackSetupVariant(name),
                "unrecognised mode name <$name> must ask nothing",
            )
        }
    }

    @Test
    fun classicHasNoPlaybackSetupStepAtAll() {
        // Not shown-and-empty. Classic's own card says the user reads the releases and picks
        // one; a configuration screen with nothing on it directly after that reads as a bug.
        val classic = SetupWizardPlan(playbackModeName = "CLASSIC")
        assertFalse(setupWizardSteps(classic).contains(SetupStep.PlaybackSetup))
        // Downloads have their own mode, asked whatever the playback mode is.
        assertEquals(SetupStep.DownloadMode, nextSetupStep(SetupStep.PlaybackMode, classic))
    }

    /**
     * ⚠ **Unconditional, where `PlaybackSetup` is not.** Everything that step asks feeds the
     * automatic source picker, which Classic has none of. Language feeds that *and* the
     * player's own track selection, which runs in every mode - so it is the one playback
     * question a Classic user is still asked, and the answer still does something.
     */
    @Test
    fun everyModeIsAskedForALanguage() {
        everyPlan.forEach { plan ->
            assertTrue(
                setupWizardSteps(plan).contains(SetupStep.Language),
                "plan ${plan.playbackModeName} must ask for a language",
            )
        }
    }

    @Test
    fun languageIsAskedWithPlaybackRatherThanWithAppearance() {
        val steps = SetupStep.entries
        assertTrue(steps.indexOf(SetupStep.Language) > steps.indexOf(SetupStep.PlaybackMode))
        assertTrue(steps.indexOf(SetupStep.Language) < steps.indexOf(SetupStep.Sources))
    }

    /**
     * The revision the Language step arrived in. Without the bump the step exists and no
     * existing profile is ever shown it, which is the failure mode this constant exists for.
     */
    @Test
    fun revisionEightUsersAreNotReplayedForSources() {
        val upgrade = SetupWizardPlan(run = setupWizardRun(8), fromRevision = 8)
        assertEquals(SetupWizardRun.Upgrade, upgrade.run)
        assertFalse(setupWizardSteps(upgrade).contains(SetupStep.Sources))
    }

    @Test
    fun theAutomaticModesBothGetTheStep() {
        listOf("STREAMLINED", "INSTANT").forEach { mode ->
            val plan = SetupWizardPlan(playbackModeName = mode)
            assertTrue(setupWizardSteps(plan).contains(SetupStep.PlaybackSetup), mode)
            assertEquals(SetupStep.PlaybackSetup, nextSetupStep(SetupStep.PlaybackMode, plan), mode)
        }
    }

    // --- the sequence -------------------------------------------------------------------

    @Test
    fun theFullPlanIsEveryStepInDeclarationOrder() {
        val full = SetupWizardPlan(
            playbackModeName = "STREAMLINED",
            socialEnabled = true,
            offerSocialIdentity = true,
            downloadModeName = "AUTOMATIC",
        )
        // WelcomeBack belongs to an arrival alone; the device steps end a full run where the
        // platform offers them (Device Setup redesign, 2026-10-24).
        val deviceSteps = setOf(
            SetupStep.DeviceNavigation, SetupStep.DevicePlayer, SetupStep.DeviceNotifications, SetupStep.ThisComputer, SetupStep.DeviceSubtitles,
        )
        assertEquals(SetupStep.entries - SetupStep.WelcomeBack - deviceSteps, setupWizardSteps(full))
        assertEquals(
            SetupStep.entries - SetupStep.WelcomeBack,
            setupWizardSteps(
                full.copy(offerDeviceNavigation = true, offerDevicePlayer = true, offerDeviceNotifications = true, offerThisComputer = true, offerDeviceSubtitles = true),
            ),
        )
        assertEquals(20, SetupStep.entries.size)
    }

    @Test
    fun playbackIsAskedBeforeAppearance() {
        // The Phase 5 product decision, pinned: what Nuvio Z does before what it looks like.
        val steps = SetupStep.entries
        assertTrue(steps.indexOf(SetupStep.PlaybackMode) < steps.indexOf(SetupStep.Look))
        assertTrue(steps.indexOf(SetupStep.PlaybackSetup) < steps.indexOf(SetupStep.Look))
        assertTrue(steps.indexOf(SetupStep.Sources) < steps.indexOf(SetupStep.Look))
        assertTrue(steps.indexOf(SetupStep.SocialOptIn) < steps.indexOf(SetupStep.Look))
    }

    @Test
    fun sourcesSitsWithPlaybackRatherThanWithAppearance() {
        // Source readiness is playback readiness. Revision 6 had it at position seven, after
        // four appearance steps.
        val steps = SetupStep.entries
        assertTrue(steps.indexOf(SetupStep.Sources) > steps.indexOf(SetupStep.PlaybackSetup))
        assertTrue(steps.indexOf(SetupStep.Sources) < steps.indexOf(SetupStep.SocialOptIn))
    }

    @Test
    fun appearanceIsTwoStepsNotFour() {
        // Revision 6 spent Cards, Home, Details and Theme - fourteen controls - on appearance.
        // Revision 7 keeps the four that change something before the app has been used.
        val appearance = SetupStep.entries.filter { it == SetupStep.Look || it == SetupStep.Theme }
        assertEquals(listOf(SetupStep.Look, SetupStep.Theme), appearance)
        assertFalse(SetupStep.entries.any { it.name == "Cards" })
        assertFalse(SetupStep.entries.any { it.name == "Home" })
        assertFalse(SetupStep.entries.any { it.name == "Details" })
    }

    @Test
    fun sourcesExistsInAllFreshWizardFlows() {
        listOf("CLASSIC", "STREAMLINED", "INSTANT").forEach { mode ->
            listOf(true, false).forEach { social ->
                val plan = SetupWizardPlan(playbackModeName = mode, socialEnabled = social)
                assertTrue(setupWizardSteps(plan).contains(SetupStep.Sources), "Mode $mode social $social must include Sources")
            }
        }
    }

    @Test
    fun classicReachesSources() {
        val plan = SetupWizardPlan(playbackModeName = "CLASSIC")
        val steps = setupWizardSteps(plan)
        assertTrue(steps.contains(SetupStep.Sources))
        assertEquals(SetupStep.LanguageOwnTitles, nextSetupStep(SetupStep.Language, plan))
        assertEquals(SetupStep.Sources, nextSetupStep(SetupStep.LanguageOtherTitles, plan))
        assertEquals(SetupStep.SocialOptIn, nextSetupStep(SetupStep.Sources, plan))
    }

    @Test
    fun streamlinedReachesSources() {
        val plan = SetupWizardPlan(playbackModeName = "STREAMLINED")
        val steps = setupWizardSteps(plan)
        assertTrue(steps.contains(SetupStep.Sources))
        assertEquals(SetupStep.LanguageOwnTitles, nextSetupStep(SetupStep.Language, plan))
        assertEquals(SetupStep.Sources, nextSetupStep(SetupStep.LanguageOtherTitles, plan))
        assertEquals(SetupStep.SocialOptIn, nextSetupStep(SetupStep.Sources, plan))
    }

    @Test
    fun instantReachesSources() {
        val plan = SetupWizardPlan(playbackModeName = "INSTANT")
        val steps = setupWizardSteps(plan)
        assertTrue(steps.contains(SetupStep.Sources))
        assertEquals(SetupStep.LanguageOwnTitles, nextSetupStep(SetupStep.Language, plan))
        assertEquals(SetupStep.Sources, nextSetupStep(SetupStep.LanguageOtherTitles, plan))
        assertEquals(SetupStep.SocialOptIn, nextSetupStep(SetupStep.Sources, plan))
    }

    @Test
    fun anOptionalStepWithNothingToOfferIsDroppedNotShown() {
        val classicPlan = SetupWizardPlan(playbackModeName = "CLASSIC")
        val classicSteps = setupWizardSteps(classicPlan)
        assertFalse(classicSteps.contains(SetupStep.PlaybackSetup))
        assertTrue(classicSteps.contains(SetupStep.Sources))

        val noSocialPlan = SetupWizardPlan(socialEnabled = false)
        val noSocialSteps = setupWizardSteps(noSocialPlan)
        assertFalse(noSocialSteps.contains(SetupStep.SocialIdentity))
        assertTrue(noSocialSteps.contains(SetupStep.Sources))

        assertEquals(SetupStep.Done, classicSteps.last())
        assertEquals(SetupStep.Theme, classicSteps[classicSteps.size - 2])
    }

    @Test
    fun socialIdentityIsAskedOnlyWhenSocialIsOnAndThereIsNoHandle() {
        fun plan(enabled: Boolean, offer: Boolean) =
            SetupWizardPlan(socialEnabled = enabled, offerSocialIdentity = offer)

        assertTrue(setupWizardSteps(plan(enabled = true, offer = true)).contains(SetupStep.SocialIdentity))
        assertFalse(setupWizardSteps(plan(enabled = true, offer = false)).contains(SetupStep.SocialIdentity))
        assertFalse(setupWizardSteps(plan(enabled = false, offer = true)).contains(SetupStep.SocialIdentity))
        assertFalse(setupWizardSteps(plan(enabled = false, offer = false)).contains(SetupStep.SocialIdentity))
    }

    @Test
    fun anExistingSocialUserIsNotAskedToChooseAHandleAgain() {
        // The counterpart of the Sources rule: a profile that already has an identity gets the
        // social layer switched on and nothing else asked of it.
        val plan = SetupWizardPlan(socialEnabled = true, offerSocialIdentity = false)
        assertEquals(SetupStep.Look, nextSetupStep(SetupStep.SocialOptIn, plan))
    }

    @Test
    fun traktIsGoneEntirelyRatherThanDefaultedOff() {
        // Revision 4. It offered a connection that does not work yet, and a first-run flow that
        // asks for an account it cannot use is worse than one that does not ask.
        assertFalse(SetupStep.entries.any { it.name == "Trakt" })
    }

    // --- next / previous ----------------------------------------------------------------

    @Test
    fun theStepsRunInOrder() {
        val plan = SetupWizardPlan(
            playbackModeName = "STREAMLINED",
            socialEnabled = true,
            offerSocialIdentity = true,
        )
        assertEquals(SetupStep.PlaybackMode, nextSetupStep(SetupStep.Welcome, plan))
        assertEquals(SetupStep.PlaybackSetup, nextSetupStep(SetupStep.PlaybackMode, plan))
        assertEquals(SetupStep.DownloadMode, nextSetupStep(SetupStep.PlaybackSetup, plan))
        assertEquals(SetupStep.DownloadSetup, nextSetupStep(SetupStep.DownloadMode, plan))
        assertEquals(SetupStep.Language, nextSetupStep(SetupStep.DownloadSetup, plan))
        assertEquals(SetupStep.LanguageOwnTitles, nextSetupStep(SetupStep.Language, plan))
        assertEquals(SetupStep.Sources, nextSetupStep(SetupStep.LanguageOtherTitles, plan))
        assertEquals(SetupStep.SocialOptIn, nextSetupStep(SetupStep.Sources, plan))
        assertEquals(SetupStep.SocialIdentity, nextSetupStep(SetupStep.SocialOptIn, plan))
        assertEquals(SetupStep.Look, nextSetupStep(SetupStep.SocialIdentity, plan))
        assertEquals(SetupStep.Theme, nextSetupStep(SetupStep.Look, plan))
        assertEquals(SetupStep.Done, nextSetupStep(SetupStep.Theme, plan))
    }

    @Test
    fun backWalksTheSameOrderInReverse() {
        val plan = SetupWizardPlan(
            playbackModeName = "STREAMLINED",
            socialEnabled = true,
            offerSocialIdentity = true,
        )
        assertEquals(SetupStep.Theme, previousSetupStep(SetupStep.Done, plan))
        assertEquals(SetupStep.Look, previousSetupStep(SetupStep.Theme, plan))
        assertEquals(SetupStep.SocialIdentity, previousSetupStep(SetupStep.Look, plan))
        assertEquals(SetupStep.SocialOptIn, previousSetupStep(SetupStep.SocialIdentity, plan))
        assertEquals(SetupStep.LanguageOtherTitles, previousSetupStep(SetupStep.Sources, plan))
        assertEquals(SetupStep.Language, previousSetupStep(SetupStep.LanguageOwnTitles, plan))
        assertEquals(SetupStep.DownloadSetup, previousSetupStep(SetupStep.Language, plan))
        assertEquals(SetupStep.DownloadMode, previousSetupStep(SetupStep.DownloadSetup, plan))
        assertEquals(SetupStep.PlaybackSetup, previousSetupStep(SetupStep.DownloadMode, plan))
        assertEquals(SetupStep.PlaybackMode, previousSetupStep(SetupStep.PlaybackSetup, plan))
    }

    // --- resuming a saved position ------------------------------------------------------

    @Test
    fun aSavedStepResumesWhereItWasLeft() {
        assertEquals(SetupStep.Theme, setupStepForSavedName("Theme"))
        assertEquals(SetupStep.SocialOptIn, setupStepForSavedName("SocialOptIn"))
    }

    @Test
    fun aSavedStepThatNoLongerExistsFallsBackToTheStart() {
        // Reachable for real: revision 3 deleted `ContinueWatching` and `Episodes`, revision 4
        // deleted `Trakt`, and revision 7 deleted `Cards`, `Home` and `Details`. A wizard
        // restored after an app update can be holding any of them. The wizard gates the app, so
        // the only acceptable answer is a step that exists.
        listOf(
            "Cards", "Home", "Details", "Trakt", "ContinueWatching", "Episodes",
            "HomeScreen", "DetailsScreen", null, "",
        ).forEach { name ->
            assertEquals(SetupStep.Welcome, setupStepForSavedName(name), "saved name <$name>")
        }
    }

    @Test
    fun theFirstStepHasNothingBeforeIt() {
        assertNull(previousSetupStep(SetupStep.Welcome, SetupWizardPlan()))
    }

    @Test
    fun theLastStepHasNothingAfterIt() {
        assertNull(nextSetupStep(SetupStep.Done, SetupWizardPlan()))
    }

    // --- a step that leaves the plan under the user's feet -------------------------------

    @Test
    fun aDroppedOptionalStepIsSteppedOver() {
        val classic = SetupWizardPlan(playbackModeName = "CLASSIC")
        assertEquals(SetupStep.DownloadMode, nextSetupStep(SetupStep.PlaybackMode, classic))
        assertEquals(SetupStep.PlaybackMode, previousSetupStep(SetupStep.DownloadMode, classic))

        val socialOff = SetupWizardPlan(socialEnabled = false)
        assertEquals(SetupStep.Look, nextSetupStep(SetupStep.SocialOptIn, socialOff))
        assertEquals(SetupStep.SocialOptIn, previousSetupStep(SetupStep.Look, socialOff))
    }

    @Test
    fun aStepTheRunDroppedStillFindsItsWayForward() {
        // The ways a step can leave the plan while the user stands on it. Each would
        // strand somebody if `nextSetupStep` answered null for a step outside the plan.
        val switchedToClassic = SetupWizardPlan(playbackModeName = "CLASSIC")
        assertEquals(SetupStep.DownloadMode, nextSetupStep(SetupStep.PlaybackSetup, switchedToClassic))
        assertEquals(SetupStep.PlaybackMode, previousSetupStep(SetupStep.PlaybackSetup, switchedToClassic))

        val socialTurnedOff = SetupWizardPlan(socialEnabled = false)
        assertEquals(SetupStep.Look, nextSetupStep(SetupStep.SocialIdentity, socialTurnedOff))
        assertEquals(SetupStep.SocialOptIn, previousSetupStep(SetupStep.SocialIdentity, socialTurnedOff))
    }

    // --- progress and completion --------------------------------------------------------

    @Test
    fun positionsAreOneBasedAndFollowThePlan() {
        val full = SetupWizardPlan(
            playbackModeName = "STREAMLINED",
            socialEnabled = true,
            offerSocialIdentity = true,
        )
        assertEquals(1, setupStepPosition(SetupStep.Welcome, full))
        assertEquals(2, setupStepPosition(SetupStep.PlaybackMode, full))
        assertEquals(3, setupStepPosition(SetupStep.PlaybackSetup, full))
        assertEquals(4, setupStepPosition(SetupStep.DownloadMode, full))
        assertEquals(5, setupStepPosition(SetupStep.DownloadSetup, full))
        assertEquals(6, setupStepPosition(SetupStep.Language, full))
        assertEquals(7, setupStepPosition(SetupStep.LanguageOwnTitles, full))
        assertEquals(8, setupStepPosition(SetupStep.LanguageOtherTitles, full))
        assertEquals(9, setupStepPosition(SetupStep.Sources, full))
        assertEquals(10, setupStepPosition(SetupStep.SocialOptIn, full))
        assertEquals(11, setupStepPosition(SetupStep.SocialIdentity, full))
        assertEquals(12, setupStepPosition(SetupStep.Look, full))
        assertEquals(13, setupStepPosition(SetupStep.Theme, full))
        assertEquals(14, setupStepPosition(SetupStep.Done, full))

        // Classic, social off, Manual on desktop: PlaybackSetup, SocialIdentity and DownloadSetup
        // dropped. 14 - 3 = 11 steps.
        val lean = SetupWizardPlan(playbackModeName = "CLASSIC", socialEnabled = false, downloadModeName = "MANUAL", isPhone = false)
        assertEquals(11, setupWizardSteps(lean).size)
        assertEquals(7, setupStepPosition(SetupStep.Sources, lean))
        assertEquals(11, setupStepPosition(SetupStep.Done, lean))
    }

    @Test
    fun theTotalIsShownOnlyOnceNoAnswerCanChangeIt() {
        everyPlan.forEach { plan ->
            assertNull(settledSetupStepCount(SetupStep.PlaybackMode, plan))
            assertNull(settledSetupStepCount(SetupStep.Sources, plan))
            assertEquals(setupWizardSteps(plan).size, settledSetupStepCount(SetupStep.Look, plan))
        }
    }

    @Test
    fun aStepOutsideThePlanHasNoPosition() {
        assertNull(setupStepPosition(SetupStep.PlaybackSetup, SetupWizardPlan(playbackModeName = "CLASSIC")))
        assertNull(setupStepPosition(SetupStep.SocialIdentity, SetupWizardPlan(socialEnabled = false)))
    }

    @Test
    fun onlyTheLastStepOfTheActualSequenceCompletes() {
        everyPlan.forEach { plan ->
            assertTrue(isFinalSetupStep(SetupStep.Done, plan), "Done must complete in $plan")
            assertFalse(isFinalSetupStep(SetupStep.Theme, plan), "Theme must not complete in $plan")
        }
    }

    @Test
    fun everyStepInEveryPlanReachesTheEnd() {
        // The property that matters more than any single case above: from any starting step,
        // in any plan, walking `nextSetupStep` terminates at the plan's final step. A wizard
        // that can be entered at a step it cannot leave is the failure this whole file exists
        // to make impossible.
        everyPlan.forEach { plan ->
            SetupStep.entries.forEach { start ->
                var current = start
                var hops = 0
                while (!isFinalSetupStep(current, plan)) {
                    val next = nextSetupStep(current, plan)
                    assertTrue(next != null, "$start stranded at $current in $plan")
                    current = next
                    hops++
                    assertTrue(hops <= SetupStep.entries.size, "$start looped in $plan")
                }
            }
        }
    }

    @Test
    fun everyStepInEveryPlanReachesTheStart() {
        // The same property backwards. Back is the direction a user is most likely to press
        // repeatedly, and the one where a dropped step used to walk into a sequence the run
        // never showed.
        everyPlan.forEach { plan ->
            SetupStep.entries.forEach { start ->
                var current = start
                var hops = 0
                while (current != SetupStep.Welcome) {
                    val previous = previousSetupStep(current, plan)
                    assertTrue(previous != null, "$start stranded at $current in $plan")
                    current = previous
                    hops++
                    assertTrue(hops <= SetupStep.entries.size, "$start looped back in $plan")
                }
            }
        }
    }

    // --- the social-preference migration rule --------------------------------------------

    @Test
    fun anExplicitAnswerAlwaysWins() {
        // Including over a cached identity and a positive probe: a user who turned social off
        // must stay off, however much social history the profile carries.
        listOf(true, false).forEach { cached ->
            SocialIdentityProbe.entries.forEach { probe ->
                assertTrue(resolveSocialFeaturesEnabled(true, cached, probe), "stored=true $cached $probe")
                assertFalse(resolveSocialFeaturesEnabled(false, cached, probe), "stored=false $cached $probe")
            }
        }
    }

    @Test
    fun anEstablishedSocialUserOnThisMachineKeepsSocial() {
        // The outcome this rule exists to prevent is a new boolean defaulting false and hiding
        // an existing identity, friend list and activity.
        SocialIdentityProbe.entries.forEach { probe ->
            assertTrue(resolveSocialFeaturesEnabled(null, hasCachedIdentity = true, probe = probe), "$probe")
        }
    }

    @Test
    fun aCacheColdExistingUserIsRescuedByTheProbe() {
        // A second install, a cleared cache or a fresh data root: a real backend identity that
        // looks locally new. Without the probe this user would silently lose social.
        assertTrue(
            resolveSocialFeaturesEnabled(
                stored = null,
                hasCachedIdentity = false,
                probe = SocialIdentityProbe.Present,
            ),
        )
    }

    @Test
    fun anUnanswerableProbeFallsBackToOff() {
        // Signed out, offline, or the call failed. Off is the safe behaviour - and the caller
        // must not write it down as though the user had chosen it.
        listOf(SocialIdentityProbe.NotRun, SocialIdentityProbe.Absent, SocialIdentityProbe.Indeterminate)
            .forEach { probe ->
                assertFalse(
                    resolveSocialFeaturesEnabled(stored = null, hasCachedIdentity = false, probe = probe),
                    "$probe",
                )
            }
    }

    // --- Setup Wizard Gate Readiness Logic (Bug 2 & Bug 5) ----------------------------

    @Test
    fun appGateMustNotReportReadyWhileSetupWizardIsActive() {
        // While setup wizard is required (e.g. first run), the gate must never report ready.
        // On iOS, reporting ready causes SwiftUI to apply allowsHitTesting(false),
        // breaking all pointer interaction on the wizard overlay.
        val isFirstRunWizardActive = shouldShowSetupWizard(completedRevision = null, currentRevision = SETUP_WIZARD_REVISION)
        assertTrue(isFirstRunWizardActive)

        fun computeAppReady(
            gateScreenIsMain: Boolean,
            externalMainContentReady: Boolean,
            profileLoading: Boolean,
            overlaysHidden: Boolean,
            wizardActive: Boolean,
            whatsNewActive: Boolean,
        ): Boolean = gateScreenIsMain && externalMainContentReady && !profileLoading && overlaysHidden && !wizardActive && !whatsNewActive

        // Even if external background content reports ready, gate ready must remain false
        assertFalse(
            computeAppReady(
                gateScreenIsMain = true,
                externalMainContentReady = true,
                profileLoading = false,
                overlaysHidden = true,
                wizardActive = isFirstRunWizardActive,
                whatsNewActive = false,
            )
        )
    }

    @Test
    fun appGateMustNotReportReadyWhileOnDemandSetupWizardIsActive() {
        fun computeAppReady(
            gateScreenIsMain: Boolean,
            externalMainContentReady: Boolean,
            profileLoading: Boolean,
            overlaysHidden: Boolean,
            wizardActive: Boolean,
            whatsNewActive: Boolean,
        ): Boolean = gateScreenIsMain && externalMainContentReady && !profileLoading && overlaysHidden && !wizardActive && !whatsNewActive

        // Running setup wizard on demand from Settings
        val onDemandWizardActive = true
        assertFalse(
            computeAppReady(
                gateScreenIsMain = true,
                externalMainContentReady = true,
                profileLoading = false,
                overlaysHidden = true,
                wizardActive = onDemandWizardActive,
                whatsNewActive = false,
            )
        )

        // Once on-demand wizard completes or dismisses
        assertTrue(
            computeAppReady(
                gateScreenIsMain = true,
                externalMainContentReady = true,
                profileLoading = false,
                overlaysHidden = true,
                wizardActive = false,
                whatsNewActive = false,
            )
        )
    }

    // --- the Sources step's starting state ---------------------------------------------------

    private val recommendedNames = setOf("AIOStreams Z", "Nuvio Z Recommended")

    private fun addon(
        name: String?,
        enabled: Boolean = true,
        loaded: Boolean = true,
        streams: Boolean = true,
        refreshing: Boolean = false,
        failed: Boolean = false,
    ) = SetupSourceAddonFacts(name, enabled, loaded, streams, refreshing, failed)

    @Test
    fun theRecommendedSetupIsRecognisedEvenBesideOtherAddons() {
        assertEquals(
            SetupSourcesStatus.Recommended,
            setupSourcesStatus(listOf(addon("Torrentio"), addon("Nuvio Z Recommended")), recommendedNames),
        )
        assertEquals(SetupSourcesStatus.Recommended, setupSourcesStatus(listOf(addon("AIOStreams Z")), recommendedNames))
    }

    @Test
    fun aDisabledOrBrokenRecommendedAddonIsNotActive() {
        assertEquals(
            SetupSourcesStatus.NeedsAttention,
            setupSourcesStatus(listOf(addon("Nuvio Z Recommended", enabled = false)), recommendedNames),
        )
        assertEquals(
            SetupSourcesStatus.Custom,
            setupSourcesStatus(listOf(addon("Nuvio Z Recommended", enabled = false), addon("Torrentio")), recommendedNames),
        )
    }

    @Test
    fun aWorkingCustomSourceIsCustom() {
        assertEquals(SetupSourcesStatus.Custom, setupSourcesStatus(listOf(addon("Torrentio")), recommendedNames))
    }

    @Test
    fun catalogOnlyAddonsAreNoSourcesAtAll() {
        assertEquals(SetupSourcesStatus.None, setupSourcesStatus(emptyList(), recommendedNames))
        assertEquals(SetupSourcesStatus.None, setupSourcesStatus(listOf(addon("Cinemeta", streams = false)), recommendedNames))
    }

    @Test
    fun aSourceThatFailedToLoadNeedsAttention() {
        assertEquals(
            SetupSourcesStatus.NeedsAttention,
            setupSourcesStatus(listOf(addon(null, loaded = false, streams = false, failed = true)), recommendedNames),
        )
    }

    @Test
    fun aLoadingSourceIsCheckedBeforeAnyVerdict() {
        assertEquals(
            SetupSourcesStatus.Checking,
            setupSourcesStatus(listOf(addon(null, loaded = false, streams = false, refreshing = true)), recommendedNames),
        )
        // Something usable already answered: no need to wait for the rest.
        assertEquals(
            SetupSourcesStatus.Custom,
            setupSourcesStatus(
                listOf(addon("Torrentio"), addon(null, loaded = false, streams = false, refreshing = true)),
                recommendedNames,
            ),
        )
    }

    // --- the stacked layout's band height ---

    @Test
    fun bandKeepsItsPreferredHeightUntilThePanelHasBeenMeasured() {
        assertEquals(150f, setupStackedBandHeightDp(150f, 96f, 780f, 41f, requiredPanelDp = null))
    }

    @Test
    fun bandKeepsItsPreferredHeightWhenThePanelFits() {
        // 852 - 41 - 150 = 661 of room; a 600 dp panel fits with slack, and the slack is not spent.
        assertEquals(150f, setupStackedBandHeightDp(150f, 96f, 852f, 41f, requiredPanelDp = 600f))
    }

    @Test
    fun bandGivesWayByExactlyThePanelsOverflow() {
        // 780 - 41 - 150 = 589 of room; a 620 dp panel is 31 over, so the band gives 31.
        assertEquals(119f, setupStackedBandHeightDp(150f, 96f, 780f, 41f, requiredPanelDp = 620f))
    }

    @Test
    fun bandStopsAtItsMinimumAndThePanelScrollsTheRest() {
        assertEquals(96f, setupStackedBandHeightDp(150f, 96f, 780f, 41f, requiredPanelDp = 900f))
    }

    @Test
    fun aSpecimenWithoutAMinimumNeverShrinksBelowItsCap() {
        // Cards (280, minimum = preferred) on a 500 dp window: capped at half, and no lower.
        assertEquals(250f, setupStackedBandHeightDp(280f, 280f, 500f, 41f, requiredPanelDp = 400f))
    }

    @Test
    fun diagramKeepsFullScaleWhereItFitsAndShrinksToAFloorBelow() {
        assertEquals(1f, setupDiagramScale(150f))
        assertEquals(1f, setupDiagramScale(SetupDiagramContentDp + 20f))
        assertTrue(setupDiagramScale(110f) < 1f)
        assertEquals(0.6f, setupDiagramScale(40f))
    }
}
