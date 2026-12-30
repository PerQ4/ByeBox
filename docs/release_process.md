# ByeBox Release Process

Короткая инструкция, как выпускать релизы в новой схеме (см. `docs/version_naming_policy.md`).
Главное правило: **апдейтер сравнивает версии по `versionCode`**, поэтому каждый релиз обязан
нести машиночитаемый `versionCode`.

Устройство кода (модули, слои, интеграция с ядром) — в `docs/architecture.md`.

## 0. Подготовка версии

1. Открой `version.properties` в корне.
2. Подними `VERSION_CODE` на **+1** (обязательно).
3. При необходимости поменяй `VERSION_MAJOR` / `VERSION_MINOR` / `VERSION_PATCH`.
4. Для пре-релиза задай `VERSION_STAGE` (`alpha` | `beta` | `rc`) и `VERSION_STAGE_NUMBER`.
   Для стабильного релиза `VERSION_STAGE` пустой, `VERSION_STAGE_NUMBER=0`.
5. `versionName` собирается автоматически: `MAJOR.MINOR.PATCH[-STAGE.N]`.

Проверить, что получилось:

```bash
./gradlew :app:assembleRelease
grep -E "VERSION_NAME|VERSION_CODE" \
  app/build/generated/source/buildConfig/release/com/perqa/byebox/BuildConfig.java
```

## Модуль tgwsproxy

`settings.gradle.kts` подключает `:tgwsproxy` из каталога `tgwsproxy/` (`tgwsproxy/app`).
Это **отдельный репозиторий**, которого нет в git ByeBox, поэтому свежий клон падает уже
на этапе конфигурации. Перед сборкой склонируйте его рядом с проектом:

```bash
git clone https://github.com/amurcanov/tg-ws-proxy-android.git tgwsproxy
```

Если каталога нет, Gradle завершается с явной ошибкой и этой же инструкцией, а не
непонятным «project directory not found».

### Изменения мобильного ядра TGWS

Для текущего интерфейса ByeBox нужны `ProxyService.activeLink`, `hasReceivedData` и `repeatedRejections`.
В локальной копии TGWS исправления уже внесены. Для восстановления на чистой базе
`540e588d15fbdf806f694fbe0b952ff044d39a07` используйте патч из основного репозитория.

Из корня ByeBox при установленных NDK r27c, cargo-ndk и Rust target aarch64-linux-android
выполните следующие команды.

```bash
cd tgwsproxy
git checkout 540e588d15fbdf806f694fbe0b952ff044d39a07
git apply --check ../patches/tgwsproxy-540e588.patch
git apply ../patches/tgwsproxy-540e588.patch
cargo test --locked
ANDROID_NDK_HOME="$HOME/Android/ndk/android-ndk-r27c" cargo ndk -t arm64-v8a --platform 24 -o app/src/main/jniLibs build --release --locked
cd ..
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Патч содержит только исходники. Gradle упаковывает готовую `libtgwsproxy.so`.
Для обработки смены сети библиотека должна экспортировать `NetworkChanged`,
а `GetStats` должен возвращать поля `responding`, `accepted` и `bad`. После обновления патча
обязательно пересоберите библиотеку и проверьте её [внутри APK](power_and_connectivity.md).
При публикации мобильного форка включите пересобранную библиотеку в его коммит.

## Пересборка ByeDPI

Gradle берёт готовую библиотеку из `app/src/main/jniLibs/arm64-v8a/`.
После правок в `app/src/main/cpp/` пересоберите её из корня проекта на Linux x86_64
с Android NDK r27c и включите полученную `libbyedpi.so` в тот же коммит.

```bash
ANDROID_NDK_HOME="$HOME/Android/ndk/android-ndk-r27c" ./build_byedpi.sh
```

Скрипт собирает только `arm64-v8a`, как задано в `abiFilters`.
Для проверки без замены библиотеки передайте путь к выходному файлу первым аргументом.

## 1. Сборка APK

```bash
./gradlew :app:assembleRelease
```

Артефакты:

- `app/build/outputs/apk/release/app-release.apk` — **основной** (и единственный) ассет для GitHub.

> ℹ️ Сборка одно-Abi (`arm64-v8a`). ABI-сплиты и universal APK отключены: при заданном
> `abiFilters` они давали два байт-идентичных APK.
>
> ℹ️ Сборка выдаёт стандартное имя AGP (`app-release.apk`). Задача, которая переименовывала
> артефакт внутри build-каталога, удалена: она периодически оставляла частичный/битый APK
> (`INSTALL_PARSE_FAILED`, ~295 КБ вместо полного). Нужное имя ассета задаётся при загрузке
> на GitHub через `?name=...` (см. ниже).

## 2. Публикация на GitHub

Нужен токен с правами на **Contents** (создание релизов и загрузка ассетов).

```bash
TAG="v1.2.0"                       # = v + versionName из version.properties
CODE=21                            # = VERSION_CODE
TOKEN="<ваш PAT>"

# 2.1. Тело релиза. Маркер с versionCode — обязателен для апдейтера!
BODY="$(cat <<EOF
### ByeBox 1.2.0

- Что нового пункт 1
- Что нового пункт 2

<!-- byebox:versionCode=\${CODE} -->
EOF
)"

# 2.2. Создать релиз (для пре-релиза добавьте \"prerelease\": true)
curl -sS -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H "Accept: application/vnd.github+json" \
  https://api.github.com/repos/PerQ4/ByeBox/releases \
  -d "{\"tag_name\":\"$TAG\",\"name\":\"ByeBox 1.2.0 ($CODE)\",\"body\":$(python3 -c 'import json,sys;print(json.dumps(sys.stdin.read()))' <<<"$BODY"),\"prerelease\":false}"

# 2.3. Загрузить APK в созданный релиз (подставьте upload_url из ответа).
# Имя ассета задаётся параметром ?name= — именно его увидит апдейтер.
UPLOAD_URL="https://uploads.github.com/repos/PerQ4/ByeBox/releases/<ID>/assets?name=ByeBox-1.2.0.apk"
curl -sS -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary @app/build/outputs/apk/release/app-release.apk \
  "$UPLOAD_URL"
```

> GitHub также кладёт в ассет поле `digest` (`sha256:...`) — апдейтер использует его для
> проверки целостности скачанного APK.

## 3. Чек-лист

- [ ] `VERSION_CODE` увеличен на 1 и уникален среди релизов.
- [ ] Тег `v<versionName>` совпадает с версией в APK.
- [ ] В описании релиза есть строка `<!-- byebox:versionCode=N -->`.
- [ ] Для alpha/beta/rc выставлен флаг **pre-release**.
- [ ] На релиз загружен `ByeBox-<versionName>.apk`.
- [ ] Блок версии в `README.md` (Version / Build / Released / Download) обновлён.

## 4. Важно про переход 9.0 → 1.2.0

Старый апдейтер (в сборке `9.0`) сравнивал версии по имени, поэтому переход на `1.2.0`
он не увидит — это разовый ручной апдейт/переустановка. Все последующие релизы
(от `1.2.x` и выше) новый апдейтер находит корректно.
