package com.perqa.byebox.ui.main

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.perqa.byebox.theme.AppTheme
import com.perqa.byebox.theme.ByeBoxTheme
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "ru-w360dp-h800dp-xhdpi")
class TgwsSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val rows = TgwsRows("ru", 1f, "expressive")
    private fun text(key: String) = compose.onNodeWithText(Loc.get(key, "ru"))

    @Test fun savesOnlyAConfirmedValidPort() {
        var saved: String? = null
        val cancelled = mutableIntStateOf(0)
        compose.setContent {
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                key(cancelled.intValue) {
                    TgwsEditorForm(rows, TgwsField.Port, rows.label("port"), "1443",
                        { cancelled.intValue++ }, { saved = it })
                }
            }
        }
        compose.onNode(hasSetTextAction()).performTextReplacement("65536")
        text("save").assertIsNotEnabled()
        text("tgws_port_bad").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("1444")
        text("cancel").performClick()
        compose.runOnIdle { check(saved == null && cancelled.intValue == 1) }
        compose.onNode(hasSetTextAction()).performTextReplacement("1444")
        text("save").performClick()
        compose.runOnIdle { check(saved == "1444") }
    }

    @Test fun keyStaysHiddenAndRegenerationCanBeCancelled() {
        val secret = "aa".repeat(16)
        var dismissed = false
        compose.setContent {
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                TgwsEditorForm(rows, TgwsField.Secret, rows.label("key"), secret, { dismissed = true }) {
                    error("Cancelled key should never be saved")
                }
            }
        }
        compose.onNodeWithContentDescription(rows.label("key_show")).assertIsDisplayed()
        text("save").assertIsNotEnabled()
        text("tgws_regen_title").performClick()
        text("save").assertIsEnabled()
        text("cancel").performClick()
        compose.runOnIdle { check(dismissed) }
    }

    @Test fun positiveTlsSwitchReadsAndUpdatesTheLegacySetting() {
        val store = com.amurcanov.tgwsproxy.SettingsStore(org.robolectric.RuntimeEnvironment.getApplication())
        kotlinx.coroutines.runBlocking { store.saveDisableSecure(true) }
        compose.setContent {
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                Column(Modifier.verticalScroll(rememberScrollState())) { TgWsProxySettingsContent() }
            }
        }
        fun awaitState(state: SemanticsMatcher) {
            compose.waitUntil(timeoutMillis = 5000) {
                compose.onAllNodes(hasText(Loc.get("tgws_tls", "ru")) and state)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        awaitState(isOff())
        text("tgws_tls").performScrollTo().performClick()
        awaitState(isOn())
        check(!kotlinx.coroutines.runBlocking { store.disableSecure.first() })
    }

    @Test fun advancedSettingsAreReachableAndCanCollapse() {
        compose.setContent {
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                Column(Modifier.verticalScroll(rememberScrollState())) { TgWsProxySettingsContent() }
            }
        }
        text("tgws_tls").assertIsOn()
        text("tgws_key").assertDoesNotExist()
        text("tgws_advanced").performScrollTo().performClick()
        text("tgws_key").performScrollTo().assertIsDisplayed()
        text("tgws_proxy_protocol").performScrollTo().assertIsDisplayed()
        text("tgws_advanced").performScrollTo().performClick()
        text("tgws_key").assertDoesNotExist()
    }

    @Test fun editorMatchesSavedFormats() {
        val worker = TgwsField.Worker
        val domains = worker.normalize("https://a.example/, b.example\nA.example")
        check(domains == "a.example,b.example" && worker.error(domains) == null)
        check(worker.error("one.example/path") != null)
        check(worker.error("") == null)
        check(TgwsField.Secret.normalize("dd" + "12".repeat(16)) == "12".repeat(16))
        check(TgwsField.Secret.error("0".repeat(31)) != null)
        check(TgwsField.Address.error("") == null && TgwsField.Bind.error("") != null)
        check(TgwsField.Address.error("127.0.0.1") == null)
        check(TgwsField.Port.error("0") != null)
        check(TgwsField.Port.error("65535") == null)
    }
}
