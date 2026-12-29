# Build Instructions (Beginner Friendly)

You do **not** need Android Studio installed to get an installable APK for **LinkLoad**. GitHub Actions builds it automatically in the cloud.

## Download the Debug APK & Source ZIP using GitHub Actions

1. **Create a GitHub repository** (public or private) on [github.com](https://github.com).
2. **Upload the LinkLoad source project** files to your repository root (including `.github/workflows/android-build.yml`, `gradlew`, `app/`, `gradle/`, `settings.gradle.kts`, and `build.gradle.kts`).
3. Open your repository on GitHub and click the **Actions** tab.
4. Select **Android Build** from the left sidebar.
5. Click **Run workflow** → choose your branch → click **Run workflow** (it also runs automatically on every push and pull request).
6. Wait for the workflow run to finish with a green checkmark (typically 3–6 minutes).
7. Click the completed workflow run to open its summary page.
8. Scroll down to **Artifacts**:
   - Click **`app-debug-apk`** to download `app-debug.apk`.
   - Click **`LinkLoad-Android-Source`** to download `LinkLoad-Android-Source.zip` (clean, independently buildable source project without caches or secrets).
9. **Transfer `app-debug.apk`** to your Android phone (USB, Google Drive, or direct download).
10. **Install the APK**: tap the file on your phone, allow **"Install unknown apps"** for that browser/file manager when prompted, and tap **Install**.

---

## Optional: Release APK Signing via GitHub Secrets

Never commit `.jks`/`.keystore` files or passwords to GitHub. To build a signed `app-release.apk` automatically:

1. Encode your release upload keystore as base64:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
2. In your GitHub repository, open **Settings → Secrets and variables → Actions → New repository secret**, and add:
   - `ANDROID_KEYSTORE_BASE64` — base64 string of your keystore
   - `STORE_PASSWORD` — keystore password
   - `KEY_PASSWORD` — key password for alias `upload`
3. Re-run **Android Build**. The signed `app-release-apk` artifact will appear alongside `app-debug-apk`.

If these secrets are not configured, the workflow still succeeds and produces `app-debug-apk` and `LinkLoad-Android-Source.zip`.

---

## Building Locally (Optional)

Requirements: JDK 17+ and Android SDK.

```bash
chmod +x gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

Output APK location: `app/build/outputs/apk/debug/app-debug.apk`.
