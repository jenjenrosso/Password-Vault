# Password Vault

**Secure Offline Password History Manager for Android**

![Password Vault Banner](store-assets/play_store_feature_graphic_1024x500.png)

Password Vault is a modern, **100% offline** Android password manager built with Kotlin, Jetpack Compose, Material 3, Room + SQLCipher, and Android Keystore. Unlike typical password managers, Password Vault preserves your **complete password change history** on a timeline alongside offline **2FA (TOTP)** codes, **recovery codes**, **images**, and **document attachments** — while declaring **zero `INTERNET` permission** in `AndroidManifest.xml`.

---

## Security & Trust Guarantees

- **Zero `INTERNET` Permission:** Verified at the Android OS level — the app physically cannot transmit a single byte over the network.
- **Double-Layer Encryption:** SQLCipher encrypted Room database (key wrapped by Android Keystore AES-256-GCM) + field-level AES-256-GCM encryption for passwords, TOTP secrets, and recovery codes.
- **Biometric + Master PIN Lock:** Hardware biometric authentication (`BiometricPrompt`) with salted PBKDF2-HMAC-SHA256 6-digit Master PIN fallback, 5-attempt lockout protection, automatic background lock, and default-on `FLAG_SECURE` screenshot protection.
- **Portable Encrypted Backups (`.pvault.json`):** GZIP-compressed, **PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM** encrypted backups (including full password history, 2FA secrets, recovery codes, logos, images, and attachments). Restorable on any new phone with your backup password.
- **Zero-Internet Cloud File Sync (SAF):** Optionally link a `.pvault.json` file in your own Google Drive / OneDrive via Android's Storage Access Framework (`takePersistableUriPermission`) — updates automatically on vault changes while keeping **zero `INTERNET` permission** in Password Vault.
- **In-App Trust Center:** Live runtime inspection of declared package permissions, hardware-backed Keystore status, root/debug environment, and security settings.

---

## Core Features

- **Password History Timeline:** Keeps all previous passwords with timestamps, strength scores, custom descriptions, show/hide, and one-tap copy.
- **Built-in Offline 2FA (RFC 6238 TOTP):** Accepts raw Base32 secrets or `otpauth://totp/...` URIs with live 30-second countdown ring and recovery codes storage.
- **Android Autofill Service (API 26+):** Biometric/PIN-guarded credential autofill across browsers and apps, plus searchable vault picker.
- **Security Audit & Statistics:** Detects reused and weak passwords, computes vault security score, category distribution, and password strength breakdown.
- **Cryptographic Password Generator:** Powered by `SecureRandom` with guaranteed character-pool inclusion and ambiguous character exclusion.
- **Live Clipboard Countdown:** Marks copied secrets with `EXTRA_IS_SENSITIVE` (Android 13+) and automatically clears clipboard after your chosen timer.
- **Media & Document Vault:** Attach unlimited screenshots, card photos, QR codes (with full-screen pinch-to-zoom viewer), and PDF/Word/Excel/TXT files inside the app's private sandbox.
- **30-Day Recycle Bin & Reminders:** Soft delete with restore + daily `WorkManager` automatic cleanup + configurable password rotation reminders.
- **Privacy-Safe Glance Widget:** Home screen favorites widget displaying only platform names (zero sensitive data), unlocking via authentication.

---

## Tech Stack & Architecture

- **Architecture:** Clean Architecture + MVVM + Repository Pattern + UseCases
- **UI:** Jetpack Compose, Material Design 3, Navigation Compose, Coil, Glance AppWidget
- **Data & Security:** Room, SQLCipher, Android Keystore, Biometric API, DataStore Preferences, WorkManager, Kotlin Serialization
- **DI:** Dagger Hilt + Hilt Work

---

## Building & Running

1. Clone this repository:
   ```bash
   git clone https://github.com/jenjenrosso/Password-Vault.git
   ```
2. Open the project folder in **Android Studio (Ladybug / Koala or newer)** with **JDK 17+**.
3. Wait for Gradle Sync to finish and run on an emulator or physical device (**Android 8.0 / API 26+**).
4. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```

---

## Fixed Release Signing (Seamless In-Place Upgrades)

To ensure every new APK updates seamlessly over the previous installation without losing saved passwords, configure a single fixed release keystore (`release.jks`) once:

1. **Generate `release.jks` once** (keep a safe offline backup of this file!):
   ```bash
   keytool -genkey -v -keystore release.jks -alias passwordvault -keyalg RSA -keysize 4096 -validity 10000
   ```
2. **Convert `release.jks` to Base64** (PowerShell):
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks")) | Set-Clipboard
   ```
3. **Add 4 GitHub Repository Secrets** (`Settings → Secrets and variables → Actions → New repository secret`):
   - `KEYSTORE_BASE64` — Base64 output from step 2
   - `KEYSTORE_PASSWORD` — Keystore password
   - `KEY_ALIAS` — `passwordvault`
   - `KEY_PASSWORD` — Key password
4. **For local signed builds in Android Studio:** Copy `keystore.properties.example` to `keystore.properties` and place `release.jks` in the project root (both are git-ignored).

Once configured, every push to `main` automatically builds a signed Release APK & Google Play AAB with an incrementing `versionCode`, and pushing a tag like `v1.1.0` automatically publishes a GitHub Release.

