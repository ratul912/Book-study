# Joyguru Book Time (জয়গুরু বুক সময়)

A complete, offline-first Android reading timer and stopwatch application built with **Kotlin**, **Jetpack Compose**, **Material 3** (Dynamic Color on Android 12+ with serene saffron/teal fallback for Android 11), **Room**, **DataStore Preferences**, and a **Foreground Service** for reliable background execution.

- **System / Launcher App Name:** `Joyguru Book Time` (for clean sorting and lookup in Android Settings & Battery Optimization lists)
- **In-App Interface Language:** Bengali (বাংলা) with English numerals (`0-9`, e.g., `12:30`)
- **Minimum Android version:** Android 11 (API 30)
- **Typography:** Locally bundled `Noto Sans Bengali` and `Noto Sans Devanagari` (ensures crisp Bengali script and the `ॐ` symbol across devices)

---

## Key Features

1. **5-Tab Book Reading & Daily Sadhana Experience**
   - Bottom navigation order: **হোম → বই → টাস্ক → ইতিহাস → সেটিংস** (adaptive `NavigationRail` on tablets/foldables).
   - Warm cream background, saffron/orange primary, soft teal secondary, with **Light (default) / Dark / System** themes and font size scaling (`ছোট` / `মাঝারি` / `বড়`).
   - Preserves all sequential book-reading features (unlimited book timers, author & page progress, stopwatch, no skip button, 1–3s short tone, 60s lock-screen alert with `+2`, `+5`, `+10` min extensions up to 2× per timer/session, stop confirmation, and session summary).
   - Adds **Sadhana Tasks** across 5 categories: **ধ্যান**, **আসন**, **প্রাণায়াম**, **মন্ত্র**, and **পূজা**, each supporting timer mode and optional daily reminder notifications.
   - **Mantra Mala Counter:** Choose **`ছোটো মালা` (`108 বার = 1 ছোটো মালা`)** or **`বড় মালা` (`1008 বার = 1 বড় মালা`)** with custom mala count and live math preview (e.g., `108 × 3 = 324 বার`, `1008 × 3 = 3024 বার`).

2. **Google Sign-In & Firestore Cloud Sync**
   - Sign in with Google via Jetpack Credential Manager (`GetSignInWithGoogleOption`).
   - Two-way sync between local **Room** database and per-user **Cloud Firestore** collections (`users/{uid}/books`, `sessions`, `tasks`, `taskCompletions`, `preferences`) so data stays fast offline and restores seamlessly on any device.

3. **Screen-Off Accurate Countdown (`AlarmClock` Mode)**
   - Both book sessions and Sadhana task timers use `AlarmManager.setAlarmClock` backed by authoritative wall-clock timestamps, Room persistence, and SystemUI native countdown chronometer notifications (`setUsesChronometer(true)`, `setChronometerCountDown(true)`), keeping countdowns accurate even while the screen is off or locked.
   - Instant `syncNow()` runs on `ON_RESUME` so displayed digits snap immediately to the true remaining time when unlocking the phone.

4. **Calendar History & Sadhana Summary**
   - Monthly interactive calendar grid with active-day dots and date filtering.
   - Summary cards for **পাঠ সেশন**, **টাস্ক সম্পন্ন**, and **মন্ত্র জপ** (`ছোটো মালা` / `বড় মালা` breakdown), alongside full reading session logs and completed Sadhana tasks.

5. **Settings & Reliability**
   - Google account card with sync status, **এখনই সিঙ্ক করুন**, and **সাইন আউট**.
   - Theme mode, font size, daily task reminders, alarm sound/tone/vibration, 60s lock-screen popup window, permissions status, and direct **Joyguru Book Time** battery optimization Allow dialog + App Info shortcut.

---

## Background, Screen-Off & Reboot Limitations

- **Background / Screen-off:** Runs via `TimerForegroundService` (`foregroundServiceType="specialUse"`), `AlarmManager.setAlarmClock` wall-clock wakeups, and SystemUI native countdown chronometers so timers never stall when the screen locks.
- **Lock-Screen Popup (Android 14+):** On Android 14 (API 34) and newer, enable **Full-screen notifications** (`USE_FULL_SCREEN_INTENT`) inside **সেটিংস → লক-স্ক্রিন পপআপ অনুমতি**.
- **Device Reboot / Process Kill:** Active book session and task states persist in Room. After reboot, `BootReceiver` restores saved state safely and reschedules daily task reminders.
- **Battery Optimization:** Uses `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to open the direct Allow dialog for **Joyguru Book Time**, plus **অ্যাপ তথ্য** (`ACTION_APPLICATION_DETAILS_SETTINGS`) for OEM devices.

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
5. **For Google Sign-In to work in GitHub-built Debug APKs:**
   - Copy the contents of your local `debug.keystore.base64` file into **GitHub Repository → Settings → Secrets and variables → Actions → `DEBUG_KEYSTORE_BASE64`**. The workflow automatically restores it so the APK SHA-1 matches Firebase.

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
