# Joyguru Book Time (জয়গুরু বুক সময়)

A complete, offline-first Android reading timer and stopwatch application built with **Kotlin**, **Jetpack Compose**, **Material 3** (Dynamic Color on Android 12+ with serene saffron/teal fallback for Android 11), **Room**, **DataStore Preferences**, and a **Foreground Service** for reliable background execution.

- **System / Launcher App Name:** `Joyguru Book Time` (for clean sorting and lookup in Android Settings & Battery Optimization lists)
- **In-App Interface Language:** Bengali (বাংলা) with English numerals (`0-9`, e.g., `12:30`)
- **Minimum Android version:** Android 11 (API 30)
- **Typography:** Locally bundled `Noto Sans Bengali` and `Noto Sans Devanagari` (ensures crisp Bengali script and the `ॐ` symbol across devices)

---

## Key Features

1. **System + 3-Second Custom Splash Screen**
   - Displays the Android system splash screen followed by a calm 3-second custom splash screen in vertical order:
     1. `ॐ`
     2. `জয়গুরু`
     3. Open book & clock artwork
     4. `বুক সময়`
   - Soft fade-in and subtle scale choreography with zero flashing or sound.
   - Plays only on a cold process launch (never when returning from background or rotating).
   - Auto-advances to Home after 3 seconds.

2. **Unlimited Sequential Book Timers**
   - Add, edit, rename, delete, and reorder (`↑`/`↓`) unlimited timers.
   - Form validation rejects blank book names and zero/invalid durations.
   - List editing is safely locked while a reading session is running, paused, or ringing.

3. **Sequential Session, Stopwatch & 60-Second Lock-Screen Alert**
   - Overall session stopwatch starts, pauses, and resumes in sync with the active session.
   - No manual "Skip / পরেরটি" button during an active session — timers run cleanly in sequence.
   - When a timer completes (even if the phone is locked via the power button):
     - Plays a single **short notification tone** (default `TYPE_NOTIFICATION`, auto-capped at ~2.5s) with one brief vibration pulse.
     - Lights up the screen and displays a dedicated **60-second lock-screen popup** (`TimerAlertActivity` via `USE_FULL_SCREEN_INTENT` + `setShowWhenLocked` + `setTurnScreenOn`).
     - Shows **+2 মিনিট**, **+5 মিনিট**, and **+10 মিনিট** extension buttons (max **2 extensions per timer per session**, reset to `0` at the start of every new session) plus a tone-stop button when ringing.
     - **Auto-advance behavior:** If the user does not add time within **60 seconds** (configurable in Settings: `10s`, `30s`, `60s`, `90s`, `120s`), a backup `AlarmManager` trigger closes the popup and automatically starts the next timer. After 2 extensions are exhausted, finishing the timer completes it and auto-starts the next timer automatically.
   - Stop button displays a confirmation dialog and saves your reading time before closing the session.
   - Completing all timers stops any tone and presents a full session summary.

4. **Local History & Daily Totals**
   - Stores every session's start time, end time, total reading time, and per-book extension counts in Room.
   - Groups reading totals by the device's **local calendar date** (`yyyy-MM-dd`).

5. **Settings & Permissions**
   - Alarm sound toggle, system ringtone/alarm picker, vibration toggle.
   - Auto-advance toggle and grace/tone duration chips (`5s` default).
   - Live status and plain Bengali explanations for `POST_NOTIFICATIONS` (Android 13+) and `SCHEDULE_EXACT_ALARM` (Android 12+).

---

## Background, Screen-Off & Reboot Limitations

- **Background / Screen-off:** Runs via `TimerForegroundService` (`foregroundServiceType="specialUse"`), monotonic `SystemClock.elapsedRealtime()` calculations, and dual `AlarmManager` wakeups (one for timer end, one backup for the 10-second grace window end) using `setExactAndAllowWhileIdle` when permitted.
- **Lock-Screen Popup (Android 14+):** On Android 14 (API 34) and newer, users may need to enable **Full-screen notifications** (`USE_FULL_SCREEN_INTENT`) for the app in system settings. A live status indicator and direct settings link are included inside **সেটিংস → লক-স্ক্রিন পপআপ অনুমতি**.
- **Device Reboot / Process Kill:** Active session state is persisted continuously in Room (`active_session_state`). After a reboot, `BootReceiver` (`BOOT_COMPLETED`) restores the saved session state in paused mode and posts a high-priority recovery notification so tapping it resumes cleanly. Due to Android 12+/14+ background foreground-service start restrictions, apps generally cannot launch audio/foreground services automatically from `BOOT_COMPLETED` without user interaction.
- **Battery Optimization:** Uses `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to open the direct Allow dialog for **Joyguru Book Time**, plus a direct **অ্যাপ তথ্য** (`ACTION_APPLICATION_DETAILS_SETTINGS`) shortcut inside **সেটিংস** so OEM phones (Xiaomi, Oppo, Vivo, Samsung, OnePlus) can easily set Battery → Unrestricted.

---

## App Icon Note

A launcher icon matching the uploaded saffron-orange `ॐ / জয়গুরু / open book & clock / বুক সময়` design is configured across `res/drawable/ic_launcher_foreground.xml`, `res/drawable/ic_launcher_background.xml`, and all `res/mipmap-*/ic_launcher*.png` densities (with circular masked `_round` icons).

If you want to drop in your exact original PNG/JPG file directly in Android Studio or your Git repository:
1. Open **Android Studio → Right-click `app` → New → Image Asset**.
2. Choose **Launcher Icons (Adaptive and Legacy)** and select your original image file.
3. Finish to overwrite `res/mipmap-*` and adaptive layers cleanly.

---

## Running in Android Studio

1. Open the project root folder in **Android Studio** (Ladybug or newer recommended, JDK 21).
2. Let Gradle sync finish automatically.
3. Connect an Android 11+ (API 30+) device or emulator.
4. Press **Run (`Shift+F10`)** on the `app` configuration.

---

## Pushing to GitHub & Downloading the APK via GitHub Actions

1. **Create a new repository** on GitHub (empty repository recommended).
2. From the project root folder, run:
   ```bash
   git init
   git add .
   git commit -m "Initial commit: Joyguru Book Time Android app"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
   git push -u origin main
   ```
3. **Watch the build:**
   - Open your GitHub repository → click the **Actions** tab.
   - The **Android APK Build** workflow (`.github/workflows/android.yml`) runs automatically on push to `main`/`master` (or manually via **Run workflow**).
4. **Download the APK:**
   - Click the completed green workflow run.
   - Scroll down to **Artifacts**.
   - Click **`joyguru-book-time-debug-apk`** to download the zip containing `app-debug.apk`.
   - Extract and install on your Android 11+ phone (enable *Install unknown apps* if prompted).

### Optional: Release Signing with GitHub Secrets

Never commit keystores or passwords to your repository. For a signed release APK/AAB:
1. Base64-encode your `.jks` keystore locally:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
2. Add these secrets under **GitHub Repository → Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` — base64 string of your upload keystore
   - `STORE_PASSWORD` — keystore password
   - `KEY_PASSWORD` — key password
   - `KEY_ALIAS` — alias name (e.g., `upload`)
3. Decode `KEYSTORE_BASE64` into `$GITHUB_WORKSPACE/my-upload-key.jks` inside a release workflow step and run `./gradlew :app:assembleRelease` or `:app:bundleRelease` (the existing `signingConfigs.release` in `app/build.gradle.kts` already reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables).

---

## Project Structure

- `app/src/main/java/com/example/MainActivity.kt` — Edge-to-edge activity host and notification intent routing
- `app/src/main/java/com/example/JoyguruApplication.kt` — Application wiring for Room, DataStore, channels, and `SessionEngine`
- `app/src/main/java/com/example/data/` — Room entities/DAOs/database, DataStore `SettingsRepository`, `TimerRepository`, domain models
- `app/src/main/java/com/example/service/` — `SessionEngine`, `TimerForegroundService`, `AlarmPlayer`, `NotificationHelper`, `TimerAlarmReceiver`, `BootReceiver`
- `app/src/main/java/com/example/ui/` — `MainViewModel`, adaptive `JoyguruApp`, screens (`SplashScreen`, `HomeScreen`, `TimerEditorSheet`, `SessionScreen`, `HistoryScreen`, `SettingsScreen`), and Material 3 theme
- `app/src/main/res/font/` — Bundled `noto_sans_bengali.ttf` and `noto_sans_devanagari.ttf`
- `.github/workflows/android.yml` — Automated GitHub Actions debug APK build & artifact upload
