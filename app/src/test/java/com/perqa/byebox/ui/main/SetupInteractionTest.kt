package com.perqa.byebox.ui.main

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.perqa.byebox.theme.AppTheme
import com.perqa.byebox.theme.ByeBoxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "ru-w412dp-h892dp-xhdpi")
class SetupInteractionTest {
    @get:Rule val compose = createComposeRule()
    private var finished: OnboardingResult? = null
    private var imports = 0

    private fun start(mode: String = "", outcome: ImportOutcome = ImportOutcome(2, true)) {
        compose.setContent {
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                OnboardingScreen(
                    language = "ru", cornerRoundness = "expressive", configs = emptyList(),
                    uiState = MainUiState(language = "ru", dnsServer = DnsServer.ADGUARD),
                    onImportSubscription = { imports++; outcome },
                    onFinish = { finished = it },
                    initialMode = mode,
                    onRequestApps = { error("Unexpected app scan") },
                    onSkip = { error("Unexpected skip") }
                )
            }
        }
    }

    private fun click(key: String) = compose.onNodeWithText(Loc.get(key, "ru")).performClick()

    private fun finish(mode: String, expectedImports: Int = 0) {
        click("setup_open")
        compose.runOnIdle {
            check(finished?.appMode == mode)
            check(finished?.dnsServer == DnsServer.ADGUARD.name)
            check(imports == expectedImports)
        }
    }

    @Test fun telegramDoesNotOfferVpnImport() {
        start()
        click("mode_tgws")
        click("onboarding_next")
        compose.onNodeWithText(Loc.get("setup_import", "ru")).assertDoesNotExist()
        finish("tgws")
    }

    @Test fun combinedModeCanFinishWithoutImport() {
        start()
        compose.onNodeWithText(Loc.get("mode_both", "ru")).assertIsSelected()
        click("onboarding_next")
        finish("both")
    }

    private fun submitSubscription() {
        compose.onNodeWithText(Loc.get("mode_vpn", "ru")).assertIsSelected()
        click("onboarding_next")
        click("setup_import")
        compose.onNodeWithText(Loc.get("onboarding_sub_placeholder", "ru"))
            .performTextInput("https://example.invalid/test")
        compose.onNode(androidx.compose.ui.test.hasText(Loc.get("setup_import", "ru")) and
            androidx.compose.ui.test.hasClickAction()).performClick()
    }

    @Test fun deviceLimitLeavesImportFormOpen() {
        start("vpn", ImportOutcome(0, true, "subscription_device_limit"))
        submitSubscription()
        compose.onNodeWithText(Loc.get("subscription_device_limit", "ru")).assertIsDisplayed()
        compose.onNodeWithText("https://example.invalid/test").assertIsDisplayed()
    }

    @Test fun vpnImportsOnce() {
        start("vpn")
        submitSubscription()
        compose.onNodeWithText("Серверов: 2").assertIsDisplayed()
        finish("vpn", 1)
    }
}
