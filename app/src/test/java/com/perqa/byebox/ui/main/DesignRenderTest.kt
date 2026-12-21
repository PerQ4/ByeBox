package com.perqa.byebox.ui.main

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.perqa.byebox.data.ProxyConfig
import com.perqa.byebox.theme.*
import com.perqa.byebox.ui.main.dashboard.*
import java.io.File
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "ru-w412dp-h892dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DesignRenderTest {
    private val sample = ProxyConfig(id = "1", name = "Амстердам", protocol = "VLESS",
        address = "192.0.2.1", port = 443, uuid = "", ping = 42, countryFlag = "🇳🇱")

    private fun render(name: String, tab: String = "main", width: Int = 412, font: Float = 1f,
                       content: @Composable ColumnScope.() -> Unit) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val root = ComposeView(activity)
        activity.setContentView(root)
        root.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                ByeBoxTheme(AppTheme.SYSTEM_DYNAMIC, darkTheme = name.endsWith("dark")) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                                content = content)
                            MainTabBar(tab, {}, onAction = {}, glassmorphic = false, modifier = Modifier.align(Alignment.BottomCenter))
                        }
                    }
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        val w = width * 2
        val h = 1784
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(image))
        val file = File("build/design/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        check((0 until h step 8).map { image.getPixel(w / 2, it) }.distinct().size > 3)
        controller.pause().stop().destroy()
    }

    @Test fun connectionStates() {
        for (dark in listOf(false, true)) {
            render(if (dark) "home-dark" else "home") {
                ConnectionPanel(if (dark) "VPN отключен" else "VPN подключён", "AdGuard DNS",
                    if (dark) ConnectionStatus.DISCONNECTED else ConnectionStatus.CONNECTED, "ru", true, false,
                    LiveTraffic("2.4 MB/s", "142 KB/s", "00:14:32", "18 MB", "306 MB")) {}
                CockpitServerCard(sample, {}, {})
                Surface(shape = ByeBoxShapes.card(true), color = MaterialTheme.colorScheme.surfaceContainer) {
                    TelegramHeader("Telegram", "Получены данные", true, true, false, "ru", {}, {})
                }
                ProfilePresetsCard(MainUiState(), {}, {}, {}, {})
            }
        }
    }

    @Test fun sections() {
        render("settings", "settings") { SettingsCategories(MainUiState(language = "ru")) {} }
        render("servers", "proxies") {
            ProxySearchField("", {}, {})
            listOf(sample, sample.copy(id = "2", name = "Хельсинки", countryFlag = "🇫🇮", ping = 57),
                sample.copy(id = "3", name = "Франкфурт", countryFlag = "🇩🇪", ping = 76)).forEach {
                ServerItemCard(it, it == sample, onSelect = {}, onDelete = {})
            }
        }
    }

    @Test fun largeType() {
        render("compact", width = 320, font = 1.4f) {
            ConnectionPanel("VPN отключен", "Системный DNS", ConnectionStatus.DISCONNECTED, "ru", true, false, LiveTraffic()) {}
            CockpitServerCard(sample, {}, {})
            TelegramHeader("Telegram", "Ждём ответ", true, true, false, "ru", {}, {})
        }
    }
}
