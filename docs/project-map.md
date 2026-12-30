# Карта ByeBox

Для точного перехода из корня используй `python3 tools/project_graph.py tgws`. Вместо `tgws` подставь ключ из таблицы. Вывод содержит текущие пути и номера строк. Без аргументов команда печатает оглавление.

```mermaid
flowchart TD
    subgraph app["Основной процесс · com.perqa.byebox"]
        MainActivity --> MainScreen
        MainScreen --> MainScreenViewModel
        MainScreen --> DashboardTab
        MainScreen --> ProxyTab
        MainScreen --> SettingsTab
        SettingsTab --> TgWsProxyUi --> SettingsStore
        DashboardTab --> DashboardScreen
        DashboardScreen --> TelegramProxyCard
        TelegramProxyCard --> QuickControls
        Widgets --> QuickControls
        Tiles --> QuickControls
        QuickControls --> ProxyController
        ProxyController --> SettingsStore
        ProxyController --> ProxyService
        ProxyService --> NativeProxy
        ProxyService --> ByeDpiController --> ByeDpiProxy
        MainScreenViewModel --> AngConfigManager --> MmkvManager
    end
    subgraph tg["TGWS · в памяти основного процесса"]
        NativeProxy -->|JNA| Rust["lib.rs · StartProxy"]
        Rust --> Proxy["proxy.rs · serve_core"]
        Proxy --> Pool["WsPool"]
        Pool --> WS["ws.rs"]
        Proxy --> Fallback["do_fallback"]
        Fallback --> Worker["CF Worker"]
        Fallback --> H2["cf_h2.rs · медиа"]
        Fallback --> CF["cf_routes.rs"]
        Fallback -. "после обрыва CF" .-> Recovery["recover_transport"]
        Recovery --> WS
        Recovery --> Direct["Telegram TCP 5222"]
        CF --> WS
        Fallback --> TCP["tcp_fallback"]
        WS --> Socks["socks.rs"]
        H2 --> Socks
        ByeDpiProxy -->|JNI| DPI["libbyedpi.so"]
        Socks -. "если включён ByeDPI" .-> DPI
    end
    MainActivity --> Launch["CoreServiceManager.startVService"]
    QuickControls --> Launch
    subgraph daemon["Процесс :RunSoLibV2RayDaemon"]
        VPN["CoreVpnService"] --> Loop["CoreServiceManager.startCoreLoop"]
        Local["CoreProxyOnlyService"] --> Loop
        Loop --> CoreConfigManager
        Loop --> CoreNativeManager --> Xray["libv2ray.aar"]
    end
    Launch -->|Android service| VPN
    Launch -->|Android service| Local
```

Стрелки показывают основные зависимости и ветви исполнения. В таблице приведён **порядок чтения**. Последние файлы часто содержат тесты. Символ после `#` задаёт точку перехода. Короткие пути разрешаются по уникальному суффиксу.

| Ключ | Задача | Где смотреть |
|---|---|---|
| start | Запуск и навигация | `ByeBoxApplication.kt` → `byebox/MainActivity.kt` → `MainScreen.kt` → `MainTabBar.kt` → `MainScreenViewModel.kt#loadDataFromMmkv` |
| setup | Первый запуск и выбор режима | `OnboardingScreen.kt#OnboardingScreen` → `FirstRun.kt#WelcomeStep` → `FirstRun.kt#SetupGuide` → `SetupInteractionTest.kt` |
| home | Экран подключения и активный сервер | `DashboardTab.kt` → `DashboardScreen.kt` → `TelegramProxyCard.kt` → `TgwsFullPage.kt` → `DesignRenderTest.kt` |
| settings | Категории, общие элементы, тема и переводы | `ui/main/SettingsTab.kt` → `MainCommonComponents.kt` → `SectionControls.kt` → `byebox/theme/Theme.kt` → `Loc.kt` → `SettingsNavigationTest.kt` → `LocParityTest.kt` |
| servers | Список, ручное добавление, JSON, QR | `ProxyTab.kt#ServerItemCard` → `JsonConfigEditorDialog.kt` → `MainScreenViewModel.kt#saveConfigFromJson` → `CustomFmt.kt#parseFull` → `QrScanActivity.kt` |
| import | Подписки и форматы ссылок | `MainScreenViewModel.kt#importSubscriptionFromUrl` → `AngConfigManager.kt#updateConfigViaSub` → `HttpUtil.kt` → `SubscriptionWebPage.kt` → `MmkvManager.kt` → `SubscriptionHttpTest.kt` → `FmtRoundTripTest.kt` |
| profiles | Пресеты и быстрое переключение | `ProfileSwitcher.kt#QuickSwitchEditScreen` → `ProfilePresetManager.kt` → `QuickControls.kt#select` → `SettingsProfileDataTest.kt` |
| controls | Плитки и быстрые команды | `QuickSettingsTilesPage.kt` → `ByeBoxTileService.kt` → `ProxyTileService.kt` → `Widgets.kt` → `WidgetViews.kt` → `QuickControls.kt` → `ControlsInteractionTest.kt` → `WidgetDesignTest.kt` |
| widgets | Цвета и макеты виджетов | `WidgetGallery.kt` → `WidgetViews.kt` → `layout/widget_panel.xml` → `values/widget_colors.xml` → `values-v31/widget_colors.xml` → `values-v34/widget_colors.xml` → `byebox/theme/Theme.kt#systemColorScheme` → `WidgetPaletteTest.kt` → `WidgetDesignTest.kt` |
| vpn | Разрешение, запуск и остановка VPN | `byebox/MainActivity.kt#handleVpnToggle` → `CoreServiceManager.kt#startVService` → `CoreVpnService.kt#configureVpnService` → `CoreServiceManager.kt#startCoreLoop` → `CoreNativeManager.kt` |
| xray | Конфигурация, маршруты и DNS | `CoreConfigManager.kt#getV2rayConfig` → `CoreOutboundBuilder.kt` → `CustomRouting.kt` → `XrayRuntimeConfig.kt` → `BundledGeoData.kt` → `XrayRuntimeConfigTest.kt` |
| tg-settings | Настройки Telegram, TLS, порт и ключ | `TgWsProxyUi.kt#TgWsProxySettingsContent` → `TgWsSettingsControls.kt` → `SettingsStore.kt` → `ProxyController.kt#startFromSavedSettings` → `TgwsSettingsTest.kt` |
| tgws | Запуск Telegram-прокси и приём клиентов | `QuickControls.kt#toggleTelegram` → `ProxyController.kt#startFromSavedSettings` → `ProxyService.kt#startProxy` → `NativeProxy.kt#startProxy` → `lib.rs#StartProxy` → `proxy.rs#run_proxy` → `proxy.rs#serve_core` |
| chat | Чаты, запросы без ответа, обрывы WS | `proxy.rs#serve_core` → `proxy.rs#do_fallback` → `cf_routes.rs#race_modes` → `ws.rs#ws_upgrade` → `proxy.rs#bridge_ws` → `cf_routes.rs#report_dead_route` → `proxy.rs#tcp_fallback` |
| mobile | Обрывы на мобильной сети, выбор IP и запасные подключения | `cf_routes.rs#race_addresses` → `cfproxy.rs#address_pair` → `proxy.rs#bridge_ws` → `proxy.rs#remember_stall` → `proxy.rs#recover_transport` → `ws.rs#ws_connect_backup` → `proxy.rs#alternate_telegram_transport_forwards_large_request_once` |
| media | Видео и файлы, HTTP/2 и WebSocket | `proxy.rs#do_fallback` → `cf_h2.rs#open_inner` → `cf_h2.rs#bridge_h2` → `cf_h2.rs#post_request_with_signal` → `cf_h2.rs#client_disconnected` → `ws.rs#recv_chunk` → `ws.rs#read_part` |
| socks | Локальный SOCKS, ByeDPI и граница процессов | `CoreProxyOnlyService.kt#connectUpstream` → `ProxyService.kt#startProxy` → `ByeDpiController.kt` → `ByeDpiProxy.kt` → `byedpi-jni.c` → `lib.rs#SetUpstreamSocks` → `socks.rs#connect_stream` |
| handoff | Смена сети и восстановление | `ProxyService.kt#observeDefaultNetwork` → `lib.rs#NetworkChanged` → `proxy.rs#network_changed` → `cf_h2.rs#network_changed` → `ProxyNetworkTrackerTest.kt` → `NetworkHandoff.kt` → `NetworkHandoffTest.kt` |
| stats | Нагрев, счётчики, пинг и журнал | `TrafficStatsManager.kt#pollTraffic` → `SessionStatsManager.kt` → `PingProbe.kt` → `AppLogger.kt` → `ui/main/LogsTab.kt` → `TrafficPollingTest.kt` → `VerifiedProbeTest.kt` |
| update | Обновление приложения и установка | `UpdateCheckScheduler.kt` → `UpdateChecker.kt` → `UpdateAvailableSheet.kt` → `UpdateDownloader.kt` → `ApkTransfer.kt` → `UpdateCheckerTest.kt` |
| build | Модули и упаковка библиотек | `settings.gradle.kts` → `version.properties` → `app/build.gradle.kts` → `tgwsproxy/app/build.gradle.kts` → `tgwsproxy/Cargo.toml` → `build_byedpi.sh` |

## Как получить небольшой фрагмент графа

```bash
python3 tools/project_graph.py bridge_ws
python3 tools/project_graph.py --refs ProxyService.kt
python3 tools/project_graph.py --path QuickControls.kt lib.rs
python3 tools/project_graph.py --check
python3 tools/project_graph.py --json > /tmp/byebox-graph.json
```

Граф строится локально по исходникам, включая новые файлы. JSON содержит узлы файлов с символами, типизированные рёбра с номерами строк и маршруты из таблицы. Поиск зависимостей учитывает Kotlin, манифесты, XML-ресурсы, экспорты JNA, JNI, модули Rust и локальные включения C. Импорты и совпадения имён служат подсказками. Уточняй фактический вызов в исходнике, особенно для перегрузок, обратных вызовов и IPC. Бинарные зависимости, сгенерированный код, старое ядро Go и исходники инструментов gomobile остаются за пределами индекса символов.

## Что легко перепутать

- `app/src/main/java/com/perqa/byebox` содержит интерфейс, а `com/v2ray/ang` в том же дереве отвечает за профили, MMKV и Xray. Интерфейс настроек TGWS находится в ByeBox. Внутри вложенной библиотеки есть одноимённые старые экраны.
- У Xray и TGWS разные процессы. Вызов `NativeProxy.setUpstreamSocks` в `CoreProxyOnlyService` меняет память процесса Xray. Проверяй, что фактически передаёт `ProxyService` в собственном процессе. Настройки TGWS хранятся в DataStore отдельно от MMKV.
- `tgwsproxy/` игнорируется родительским Git. [Восстановление модуля и сборка](release_process.md) описывают базу `540e588`, патч и NDK. При работе с Rust проверяй `git -C tgwsproxy status --short` и соответствие `patches/tgwsproxy-540e588.patch`. Gradle берёт уже собранную библиотеку arm64-v8a.
- [Диагностика сети](power_and_connectivity.md) описывает счётчики и тесты. [Сетевые данные](network_data.md) охватывают GeoIP, GeoSite и правила. [Версия](version_naming_policy.md) задаётся через `version.properties`.

## Проверки по области изменений

| Изменение | Команда из корня |
|---|---|
| Kotlin и Compose | `./gradlew :app:testDebugUnitTest` |
| Отдельный экран | `./gradlew :app:testDebugUnitTest --tests '*SettingsNavigationTest'` |
| Rust | `(cd tgwsproxy && cargo test --locked)` |
| Локальный запуск и смена сети | `(cd tgwsproxy && cargo build --locked) && python3 tools/check_tgws_lifecycle.py` |
| APK и Android Lint | `./gradlew :app:assembleDebug :app:lintDebug` |
