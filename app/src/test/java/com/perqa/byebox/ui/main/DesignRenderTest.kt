package com.perqa.byebox.ui.main

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.perqa.byebox.data.SettingsProfileData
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
                            if (tab.isNotEmpty()) MainTabBar(tab, {}, onAction = {}, glassmorphic = false, modifier = Modifier.align(Alignment.BottomCenter))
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
        val colors = mutableSetOf<Int>()
        for (y in 0 until h step 8) for (x in 0 until w step 8) colors += image.getPixel(x, y)
        check(colors.size > 12) { "Empty preview: $name" }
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

    @Test fun adaptiveControls() {
        render("form-compact-dark", "", 320, 1.4f) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ServerAddressFields("server.example", {}, "65535", {}, "ru")
                Spacer(Modifier.height(16.dp))
                SegmentedSelector(
                    "Транспорт", listOf("tcp" to "TCP", "ws" to "WebSocket", "grpc" to "gRPC"), "ws", {}
                )
                Spacer(Modifier.height(16.dp))
                SegmentedSelector(
                    "Ветка обновлений", listOf(0 to "Стабильная", 1 to "Экспериментальная"), 1, {}
                )
            }
        }
        render("key-compact", "", 320, 1.4f) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                val rows = TgwsRows("ru", 1f, "expressive")
                TgwsEditorForm(rows, TgwsField.Secret, rows.label("key"), "01".repeat(16), {}, {})
            }
        }
        render("home-compact-dark", "main", 320, 1.4f) {
            ConnectionPanel("VPN подключён", "Системный DNS", ConnectionStatus.CONNECTED, "ru", true, false,
                LiveTraffic("2.4 MB/s", "142 KB/s", "00:14:32", "306 MB", "18 MB")) {}
            CockpitServerCard(sample, {}, {})
        }
        render("servers-compact", "proxies", 320, 1.4f) {
            ProxySearchField("", {}, {})
            ServerItemCard(sample, true, onSelect = {}, onDelete = {})
            ServerItemCard(sample.copy(id = "2", name = "Хельсинки · Финляндия"), false,
                onSelect = {}, onDelete = {})
        }
        render("tgws-panel", "", 320, 1.4f) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    TelegramExpandedContent(androidx.compose.ui.platform.LocalContext.current, "ru",
                        false, true, 4, "1443", "packages", {}, "expressive")
                }
            }
        }
    }

    @Test fun tgwsSettings() {
        fun settings(name: String, width: Int, font: Float) {
            render(name, "", width, font) {
                SectionHeader("Telegram", "ru", {})
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    TgWsProxySettingsContent()
                }
            }
        }
        settings("tgws-settings", 412, 1f)
        settings("tgws-compact-dark", 320, 1.4f)
        render("tgws-extra-dark", "") {
            SectionHeader("Telegram", "ru", {})
            val rows = TgwsRows("ru", 1f, "expressive")
            with(rows) {
                SettingsGroup(label("performance")) {
                    TgwsNumberRow(4, {}, false, scale, corners, language)
                    TgwsNumberRow(0, {}, true, scale, corners, language)
                }
                SettingsGroup(label("core_title")) {
                    Edit(androidx.compose.material.icons.Icons.Default.Key, label("key"), "abc", TgwsField.Secret, top = true) {}
                    Edit(androidx.compose.material.icons.Icons.Default.CloudQueue, label("worker_domains"), "", TgwsField.Worker, bottom = true) {}
                }
            }
        }
    }

    @Test fun jsonEditorPreservesRejectedDraft() {
        val editor = JsonEditorState("original")
        var saved = false
        editor.edit("{")
        editor.save({ _, _ -> error("Invalid JSON") }, { saved = true })
        check(editor.error == "json_editor_invalid")
        editor.edit("{}")
        var complete: ((Boolean) -> Unit)? = null
        editor.save({ _, result -> complete = result }, { saved = true })
        editor.edit("blocked while saving")
        editor.save({ _, _ -> error("Duplicate submission") }, {})
        check(editor.saving && editor.text == "{}")
        checkNotNull(complete)(false)
        check(!saved && !editor.saving && editor.error == "json_editor_rejected" && editor.text == "{}")
        render("json-compact-dark", "", 320, 1.4f) {
            JsonEditorContent(editor, "Амстердам", "ru", {}, {})
        }
        editor.edit("""{"outbounds":[{"protocol":"freedom"}]}""")
        editor.save({ _, result -> result(true) }, { saved = true })
        check(saved && editor.error == null)
        editor.reset()
        check(!editor.changed)
    }

    @Test fun secondaryScreens() {
        render("welcome", "") { WelcomeStep("ru", SetupMode.Both, {}, {}, {}, {}) }
        render("logs", "") {
            SectionHeader(Loc.get("title_logs", "ru"), "ru", {})
            LogPanel("ru", listOf("[INFO] Подключено", "[WARNING] Задержка 150 мс",
                "[ERROR] Время ожидания истекло"), 0, {}, {}, {})
        }
        render("logs-dark", "", width = 320, font = 1.4f) {
            SectionHeader(Loc.get("title_logs", "ru"), "ru", {})
            LogPanel("ru", emptyList(), 1, {}, {}, {})
        }
        render("telegram-dark", "", width = 320, font = 1.4f) {
            SectionHeader("Telegram", "ru", {})
            TgwsNumberRow(4, {}, false, 1f, "expressive", "ru")
            TgwsNumberRow(0, {}, true, 1f, "expressive", "ru")
        }
        render("sort", "", width = 320, font = 1.4f) { ProxyToolsSheet(NodeSortMode.PING, {}) }
        render("camera-dark", "") { ScannerOverlay("ru", false, {}, {}) }
        render("profile", "", width = 320, font = 1.4f) {
            SectionHeader(Loc.get("profile_settings", "ru"), "ru", {})
            SettingsGroup(Loc.get("vpn_group_title", "ru")) {
                SettingsSwitchRow(Loc.get("ipv6_tunnel", "ru"), Loc.get("ipv6_tunnel_sub", "ru"),
                    true, top = true, onCheckedChange = {})
                SettingsSwitchRow(Loc.get("prefer_ipv6", "ru"), Loc.get("prefer_ipv6_sub", "ru"),
                    false, bottom = true, onCheckedChange = {})
            }
        }
    }

    @Test fun pickersAndUpdates() {
        val presets = listOf(SettingsProfileData(id = "base", name = "По умолчанию"),
            SettingsProfileData(id = "2", name = "Домашняя сеть", assignedConfigId = "FASTEST"))
        render("manage", "") {
            QuickSwitchManagerScreen(presets, "base", listOf(sample), {}, {}, {}, {}, {}, {}, MainUiState(language = "ru"))
        }
        render("edit-dark", "") {
            QuickSwitchEditScreen(presets.last(), listOf(sample), emptyList(), {}, MainUiState(language = "ru"), {}, {})
        }
        render("presets", "") {
            ProfileServerChoices(listOf(sample), "FASTEST", {}, "ru")
        }
        render("update", "", width = 320, font = 1.4f) {
            UpdateContent("1.6.0-beta.2", "### Интерфейс\n- Обновлены настройки и журнал.",
                com.perqa.byebox.core.UpdateDownloadState.Idle, "ru", {}, {}, {}, {})
        }
        render("tiles", "") {
            SectionHeader(Loc.get("tiles_title", "ru"), "ru", {})
            QuickSettingsTilesPage(1f, "expressive", "ru", true)
        }
        render("camera-live-dark", "") { ScannerOverlay("en", true, {}, {}) }
    }

    @Test fun quickProfiles() {
        val items = listOf("Дом", "Работа", "В дороге").map { com.perqa.byebox.controls.Preset(it, it) }
        render("quick-profiles", "") {
            com.perqa.byebox.controls.ProfilePicker(com.perqa.byebox.controls.Profiles(items, "Работа"),
                androidx.compose.ui.platform.LocalContext.current, {}, {})
        }
    }

    @Test fun widgetGallery() {
        render("widget-gallery", "") {
            com.perqa.byebox.widget.WidgetGallery(androidx.compose.ui.platform.LocalContext.current, true, true)
        }
    }

    @Test fun setupScreens() {
        render("welcome-dark", "", width = 320, font = 1.4f) {
            WelcomeStep("ru", SetupMode.Telegram, {}, {}, {}, {})
        }
        render("guide", "") { SetupGuide("ru", SetupMode.Both, 0, false, {}, {}, {}, {}) }
        render("guide-dark", "") { SetupGuide("ru", SetupMode.Telegram, 0, true, {}, {}, {}, {}) }
        render("guide-vpn", "") { SetupGuide("en", SetupMode.Vpn, 3, true, {}, {}, {}, {}) }
        render("import", "") { ImportStep("zh", "", false, "onboarding_sub_fail", {}, {}) }
    }

    @Test fun modeOptions() {
        check(SetupMode.entries.map { it.id }.toSet() == setOf("vpn", "both", "tgws"))
        check(SetupMode.Telegram.options() == listOf(SetupPage.Appearance, SetupPage.Tiles))
        check(SetupMode.Vpn.options() == SetupMode.Both.options())
        check(SetupPage.Dns in SetupMode.Vpn.options())
        for (locale in listOf("ru", "en", "zh")) {
            for (mode in SetupMode.entries) {
                val key = "setup_${mode.id}"
                check(Loc.get(key, locale) != key)
            }
        }
    }

    @Test fun bufferSteps() {
        var current = 0
        check(adjacentBufferKb(0, false) == 0)
        while (current < 4096) {
            val next = adjacentBufferKb(current, true)
            check(next > current && next <= 4096)
            check(adjacentBufferKb(next, false) == current)
            current = next
        }
        check(adjacentBufferKb(4096, true) == 4096)
    }

    @Test fun largeType() {
        render("compact", width = 320, font = 1.4f) {
            ConnectionPanel("VPN отключен", "Системный DNS", ConnectionStatus.DISCONNECTED, "ru", true, false, LiveTraffic()) {}
            CockpitServerCard(sample, {}, {})
            TelegramHeader("Telegram", "Ждём ответ", true, true, false, "ru", {}, {})
        }
    }
}
