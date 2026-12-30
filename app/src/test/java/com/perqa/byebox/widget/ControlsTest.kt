package com.perqa.byebox.widget

import android.app.Application
import android.content.Context
import android.service.quicksettings.Tile
import android.view.View
import android.widget.*
import com.perqa.byebox.R
import com.perqa.byebox.controls.*
import com.perqa.byebox.service.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class ProfileActionTest {
    private val home = Preset("base", "Дом")
    private val work = Preset("work", "Работа")

    @Test fun singleProfileAndRepeatedSelectionNeverSwitch() {
        val state = Profiles(listOf(home), home.id)
        assertFalse(state.needsPicker)
        assertNull(state.other)
        assertFalse(state.canSelect(home.id))
        assertFalse(state.canSelect("deleted"))
    }

    @Test fun twoProfilesSwitchInEitherDirectionById() {
        val profiles = listOf(home, work)
        for ((from, to) in listOf(home to work, work to home)) {
            val state = Profiles(profiles, from.id)
            assertFalse(state.needsPicker)
            assertEquals(to, state.other)
            assertTrue(state.canSelect(to.id))
        }
    }

    @Test fun multipleProfilesRequireExplicitValidChoice() {
        val duplicateName = Preset("travel", work.name)
        val state = Profiles(listOf(home, work, duplicateName), work.id)
        assertTrue(state.needsPicker)
        assertNull(state.other)
        assertTrue(state.canSelect(duplicateName.id))
        assertFalse(state.canSelect(work.id))
        assertFalse(state.canSelect("deleted"))
    }

    @Test fun proxyNeedsTrafficBeforeReportingOnline() {
        assertEquals(Status.OFF, telegramStatus(false, false, false, true))
        assertEquals(Status.STARTING, telegramStatus(true, false, false, false))
        assertEquals(Status.STARTING, telegramStatus(false, true, false, false))
        assertEquals(Status.LISTENING, telegramStatus(false, true, true, false))
        assertEquals(Status.ONLINE, telegramStatus(false, true, true, true))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [30, 33], qualifiers = "ru-w360dp-h800dp-xhdpi")
class ControlsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun widgetActionsAndChronometersSurviveReapplication() {
        val online = previewState(app).copy(sessionBase = 1234L)
        val off = previewState(app, false)
        for (kind in WidgetKind.entries) {
            for (wide in if (kind.mini) listOf(false, true) else listOf(false)) {
                val root = widgetViews(app, kind, online, wide).apply(app, FrameLayout(app))
                val targets = if (kind == WidgetKind.PANEL)
                    listOf(R.id.widget_profile, R.id.widget_power, R.id.widget_telegram, R.id.widget_summary)
                else listOf(android.R.id.background)
                targets.forEach { id -> assertTrue(kind.name, root.findViewById<View>(id).hasOnClickListeners()) }
                val clock = root.findViewById<Chronometer>(R.id.widget_clock)
                if (clock != null && !kind.telegram) {
                    assertEquals(1234L, clock.base)
                    assertEquals(View.VISIBLE, clock.visibility)
                }
                widgetViews(app, kind, off, wide).reapply(app, root)
                if (clock != null) assertEquals(View.GONE, clock.visibility)
                widgetViews(app, kind, online, wide).reapply(app, root)
                if (clock != null && !kind.telegram) assertEquals(View.VISIBLE, clock.visibility)
            }
        }
    }

    @Test fun panelResizesWithoutLosingTimerOrProfileAction() {
        val state = previewState(app).copy(sessionBase = 9999L)
        val root = widgetViews(app, WidgetKind.PANEL, state, compactPanel = true).apply(app, FrameLayout(app))
        val row = root.findViewById<View>(R.id.widget_caption_row)
        assertEquals(View.GONE, row.visibility)
        assertTrue(root.findViewById<View>(R.id.widget_profile).hasOnClickListeners())
        widgetViews(app, WidgetKind.PANEL, state).reapply(app, root)
        assertEquals(View.VISIBLE, row.visibility)
        assertEquals(9999L, root.findViewById<Chronometer>(R.id.widget_clock).base)
    }

    @Test fun vpnAndProfileOpenDifferentPrivateActions() {
        val panel = widgetViews(app, WidgetKind.PANEL, previewState(app)).apply(app, FrameLayout(app))
        for ((target, action) in listOf(R.id.widget_profile to Control.PROFILE, R.id.widget_power to Control.VPN)) {
            assertTrue(panel.findViewById<View>(target).performClick())
            val intent = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
            assertEquals(ControlActivity::class.java.name, intent.component?.className)
            assertEquals(action.name, intent.action)
            assertFalse(app.packageManager.getActivityInfo(intent.component!!, 0).exported)
        }
    }

    @Test fun aSingleProfileExplainsHowToAddAnotherWithoutStartingAnything() {
        val only = Profiles(listOf(Preset("base", "Дом")), "base")
        ControlActivity.switchPair(app, only)
        assertEquals(app.getString(R.string.widget_one_profile), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        assertNull(org.robolectric.Shadows.shadowOf(app).nextStartedService)
    }

    @Test fun previewsAreInert() {
        for (kind in WidgetKind.entries) {
            val view = widgetViews(app, kind, previewState(app), preview = true).apply(app, FrameLayout(app))
            assertFalse(view.hasOnClickListeners())
            assertFalse(view.findViewById<View>(R.id.widget_power)?.hasOnClickListeners() == true)
        }
    }

    @Test fun tileStatesAreIndependentAndHaveDistinctIcons() {
        val active = previewState(app)
        val state = active.copy(vpn = Status.STARTING, telegram = Status.LISTENING)
        assertEquals(Tile.STATE_UNAVAILABLE, QuickTile.VPN.presentation(app, state).state)
        assertEquals(Tile.STATE_ACTIVE, QuickTile.TELEGRAM.presentation(app, state).state)
        assertEquals(app.getString(R.string.widget_waiting), QuickTile.TELEGRAM.presentation(app, state).detail)
        assertEquals(app.getString(R.string.widget_connected), QuickTile.TELEGRAM.presentation(app, active).detail)
        assertEquals(active.profiles.current?.name, QuickTile.PROFILE.presentation(app, active).detail)
        assertEquals(3, QuickTile.entries.map { it.icon }.distinct().size)
    }

    @Test fun removalOnlyClearsTheRemovedTile() {
        val prefs = app.getSharedPreferences(QuickTile.PREFS, Context.MODE_PRIVATE)
        QuickTile.entries.forEach { it.markAdded(app, true) }
        QuickTile.PROFILE.markAdded(app, false)
        assertFalse(prefs.getBoolean("PROFILE", true))
        assertTrue(prefs.getBoolean("VPN", false))
        assertTrue(prefs.getBoolean("TELEGRAM", false))
    }
}
