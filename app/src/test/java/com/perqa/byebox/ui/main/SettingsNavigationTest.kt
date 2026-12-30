package com.perqa.byebox.ui.main

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.perqa.byebox.theme.AppTheme
import com.perqa.byebox.theme.ByeBoxTheme
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = Application::class, qualifiers = "ru-w412dp-h892dp-xhdpi")
class SettingsNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openSettingsPagesAndReturnToCategories() {
        val model = Mockito.mock(MainScreenViewModel::class.java)
        Mockito.doReturn(MutableStateFlow("both")).`when`(model).appMode
        Mockito.doReturn(MutableStateFlow("main")).`when`(model).defaultTabId
        Mockito.doReturn(MutableStateFlow(listOf("main", "proxies", "settings"))).`when`(model).tabOrder
        Mockito.doReturn(MutableStateFlow(emptyList<InstalledAppInfo>())).`when`(model).installedAppsState
        Mockito.doReturn(MutableStateFlow(false)).`when`(model).autoRefreshSubsOnStartup
        Mockito.doReturn(MutableStateFlow(false)).`when`(model).autoPingOnStartup
        Mockito.doReturn(MutableStateFlow(true)).`when`(model).periodicPingEnabled
        Mockito.doReturn(MutableStateFlow(30)).`when`(model).periodicPingIntervalSec
        var barVisible = true
        lateinit var root: View
        compose.setContent {
            root = LocalView.current
            ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        SettingsTab(MainUiState(language = "ru"), model, {}, { barVisible = it })
                    }
                }
            }
        }
        fun render(name: String) {
            compose.runOnIdle {
                check(!barVisible)
                val image = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(image))
                val file = File("build/design/page-$name.png")
                file.parentFile?.mkdirs()
                file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        for ((key, end) in listOf(
            "submenu_connection" to "periodic_ping_interval",
            "submenu_rules" to "fake_dns",
            "title_telegram" to "tgws_advanced",
            "submenu_appearance" to "tab_order_open",
            "tiles_title" to "tiles_tgws",
            "submenu_system" to "settings_backup",
            "title_logs" to ""
        )) {
            val label = Loc.get(key, "ru")
            compose.onNodeWithText(label).performScrollTo().performClick()
            compose.onNodeWithContentDescription(Loc.get("back", "ru")).assertIsDisplayed()
            render(key)
            if (end.isNotEmpty()) {
                compose.onNodeWithText(Loc.get(end, "ru")).performScrollTo().assertIsDisplayed()
                render("$key-end")
            }
            compose.onNodeWithContentDescription(Loc.get("back", "ru")).performClick()
            compose.onNodeWithText(Loc.get("title_settings", "ru")).assertExists()
            compose.runOnIdle { check(barVisible) }
        }
    }
}
