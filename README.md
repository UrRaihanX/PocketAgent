# PocketAgent (OpenCode + Antigravity for Android)

A clean, minimal, 100% auditable native Android app (Kotlin + Jetpack Compose + Material 3) built strictly for **OpenCode** and **Google Antigravity (`agy`)** — with **zero** telemetry, **zero** ads, **zero** binary blobs, and **zero** extra agents.

## Why This Is Safe to Audit
- **100% plain-text source code**: Every file in this repository is human-readable (`.kt`, `.xml`, `.kts`, `.yml`, `.sh`). Even `gradle-wrapper.jar` is omitted because GitHub Actions installs Gradle 8.10.2 cleanly.
- **Minimal permissions**: Only `INTERNET` and `com.termux.permission.RUN_COMMAND`. Uses Android's Storage Access Framework (SAF) for code editing instead of `MANAGE_EXTERNAL_STORAGE`.
- **Localhost-only cleartext**: `network_security_config.xml` blocks HTTP globally and allows it **only** for `127.0.0.1` / `localhost`.

## How to Build Your Own APK on Phone (No PC Needed)
1. Create a new **private** GitHub repository (e.g., `PocketAgent`).
2. Extract `PocketAgent-Android.zip` and upload all files (keeping the `.github/workflows/build-apk.yml` folder) to your repository's `main` branch.
3. Open the **Actions** tab on GitHub → click **Build PocketAgent APK** → wait ~2–3 minutes.
4. Download the **`PocketAgent-debug-apk`** artifact, unzip it, and install `app-debug.apk` on your phone.

## How to Connect OpenCode & Antigravity
1. Install official open-source **Termux** (from F-Droid or official GitHub releases).
2. Run `bash scripts/termux_setup.sh` inside Termux (enables `allow-external-apps=true`).
3. Open **PocketAgent → Runner** tab to start `opencode serve --port 4096` or `agy --hub --port 1235`, or switch to the **Antigravity Web** tab to use Google's official Remote Agents (`https://antigravity.google.com`) directly.
