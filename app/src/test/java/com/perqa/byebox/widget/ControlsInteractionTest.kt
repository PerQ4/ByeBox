package com.perqa.byebox.widget

import android.app.Application
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.perqa.byebox.controls.*
import com.perqa.byebox.theme.ByeBoxTheme
import com.perqa.byebox.ui.main.QuickSettingsTilesPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33], qualifiers = "ru-w412dp-h892dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ControlsInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val profiles = Profiles(listOf(
        Preset("base", "Дом"), Preset("work", "Работа"), Preset("travel", "В дороге")
    ), "work")
    private var selected: String? = null
    private var dismissed = false

    private fun picker(items: Profiles = profiles) {
        compose.setContent {
            ByeBoxTheme {
                ProfilePicker(items, LocalContext.current, onDismiss = { dismissed = true }) { selected = it }
            }
        }
        compose.onNodeWithText("Выберите профиль").assertIsDisplayed()
    }

    @Test fun chooserReturnsTheRequestedId() {
        picker()
        compose.onNodeWithText("В дороге").assertIsDisplayed().assertHasClickAction().performClick()
        compose.runOnIdle { check(selected == "travel" && !dismissed) { "Selected $selected, dismissed $dismissed" } }
    }

    @Test fun lastProfileIsReachableByScrolling() {
        picker(Profiles((1..25).map { Preset("id$it", "Профиль $it") }, "id1"))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(24)
        compose.onNodeWithText("Профиль 25").assertIsDisplayed().performClick()
        compose.runOnIdle { check(selected == "id25" && !dismissed) }
    }

    @Test fun currentProfileDismissesWithoutAnAction() {
        picker()
        compose.onNodeWithText("Работа").performClick()
        compose.runOnIdle { check(dismissed && selected == null) }
    }

    @Test fun telegramOnlyGalleryHidesVpnActions() {
        compose.setContent {
            ByeBoxTheme {
                QuickSettingsTilesPage(1f, "expressive", "ru", showTgws = true, showVpn = false)
            }
        }
        compose.onNodeWithText("ByeBox VPN").assertDoesNotExist()
        compose.onNodeWithText("На рабочем столе").performClick()
        compose.onNodeWithText("Плитка Telegram").assertIsDisplayed()
        compose.onNodeWithText("Плитка VPN").assertDoesNotExist()
        compose.onNodeWithText("В шторке").performClick()
        compose.onNodeWithText("Добавить").assertIsDisplayed()
    }
}
