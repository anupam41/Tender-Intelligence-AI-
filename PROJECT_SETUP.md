# Build and test Tender Radar

The Android project uses JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3 and Android SDK 35. The minimum Android version is 8.0 (API 26). Install SDK platform 35 and build tools 35.0.0 and set ANDROID_HOME to the SDK directory.

From the repository root, run the following commands.

```sh
bash tests/fixtures.sh
gradle :app:lintDebug :app:assembleDebug
gradle :app:connectedDebugAndroidTest
```

The fixture script needs Node.js with the built-in test runner and a JDK on PATH. The connected tests need a disposable emulator or test device. They replace local scan fixtures and exercise SQLite transactions, deadline changes, report content, scroll position with 500 bids and a foreground-service scan while the dashboard is in the background. Their GeM listing is local and deterministic.

**Verify Tender Radar** in GitHub Actions also builds the pre-change main revision and installs the new debug APK over it on an emulator. It checks that a pre-existing quoted tender survives two launches. **Build Android APK** assembles the installable artifacts. To generate a release, use its signed-release option with the project's existing signing secrets. The workflow verifies the release signature before uploading the APK. Keep the existing release key to deliver updates to installed copies.

## Optional AI gateway

Start OmniRoute on the same phone and configure the provider and model there. Tender Radar connects to `http://127.0.0.1:20128/v1/chat/completions`. Open **AI settings**, enter the configured model ID and the gateway key if required, and tap **Test local connection**. Android Keystore protects the saved gateway credential. Provider credentials belong in OmniRoute.

While the dashboard is visible it can queue PDF assessments. A request includes the bid number, title, listing deadline and up to the first 18,000 extracted characters of the selected PDF. The gateway routes the request to the configured model provider. The app can continue collecting GeM listings when the gateway is offline.
