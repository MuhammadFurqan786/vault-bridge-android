# Vault Bridge

A small Android app, in Kotlin and Jetpack Compose, that stores secrets in an encrypted on-device vault and lets a web page ask for one. Nothing is handed over until the user approves. The page can run inside the app's WebView or in Chrome through a Custom Tab. There's also a Google Play Billing subscription screen.

<p>
  <img src="docs/approval.png" width="260" alt="A web page asks for a secret and the app shows an Allow or Deny dialog">
  <img src="docs/reply.png" width="260" alt="After Allow once, the page receives the secret">
</p>

## Features

- **Encrypted vault.** AES-256-GCM using a key generated inside Android Keystore. Only ciphertext reaches disk, and the vault file is excluded from cloud backup and device transfer.
- **WebView bridge with approval.** A page served by the app posts a JSON request. The app checks where the request came from, validates it, shows the user what the site wants, and replies only after "Allow once".
- **Custom Tabs round trip.** Opens a page in Chrome as a Custom Tab with a random `state` value, then accepts `vaultbridge://callback` only when that state matches. This is the same check an OAuth redirect uses. If no browser supports Custom Tabs, it falls back to a normal browser.
- **Play Billing subscription.** A Billing Library 9 wrapper for one subscription. It handles pending purchases (no access until payment clears), acknowledgement, and restoring purchases. By default the app uses a fake billing source, so it runs without a Play Console setup.

## Architecture

One module, organised by feature. Each feature has `domain` (plain Kotlin, no Android), `data` (Android and Play implementations) and `presentation` (ViewModel + Compose). Dependencies point inward.

```
app/src/main/java/dev/furqan/vaultbridge/
  core/Result.kt                 Result<T> and sealed Failure. Nothing throws across a layer.
  feature/
    vault/
      domain/   VaultRepository, SecretCipher, SecretStore
      data/     KeystoreCipher (AES-GCM in AndroidKeyStore), PrefsSecretStore (ciphertext only)
      presentation/
    bridge/
      domain/   BridgeRequestParser, OriginPolicy, BridgeResponse
      presentation/ BridgeViewModel, BridgeScreen (WebView + WebViewAssetLoader + WebMessageListener)
    tabs/
      domain/   TabSessions (state generation), CallbackParser (state check)
      data/     CustomTabsLauncher
      presentation/
    billing/
      domain/   BillingRepository, EntitlementRules, PurchaseSnapshot
      data/     PlayBillingRepository (Billing 9), FakeBillingRepository (default)
      presentation/
  VaultBridgeApp.kt              manual dependency wiring
  MainActivity.kt                four tabs, handles the vaultbridge://callback intent
app/src/main/assets/web/index.html   the test page the WebView loads
```

`domain` never imports Android or Play classes, which is why most of the logic can be tested on the plain JVM.

## Decisions worth explaining

**`addWebMessageListener`, not `addJavascriptInterface`.** My first plan was the classic `@JavascriptInterface`. The trouble is that it can't tell which frame or origin called it, and it injects the object into every frame, iframes included. `WebViewCompat.addWebMessageListener` gives the real `sourceOrigin` of each message and only injects the object into frames that match an allow-list. The origin the app checks always comes from WebView, never from the message body, so a page can't claim to be someone else. There's a test for exactly that.

**The page is served over https, not `file://`.** `WebViewAssetLoader` serves the bundled page at `https://appassets.androidplatform.net`. That gives it a real origin to allow-list, and it means file access can be switched off completely.

**One approval prompt at a time.** If a request arrives while another is waiting, it's refused, not queued. A page can't stack dialogs to catch a tap meant for something else.

**A callback session is single use, even when the callback is bad.** A forged callback clears the pending session, so a later real callback is refused too. That lets a hostile app cancel your flow, but it can't replay or guess its way in. I took the annoyance over the risk.

**Fake billing by default.** Real Play Billing only works for a signed build uploaded to a Play testing track with a configured product. I didn't want "clone and run" to depend on that. `BuildConfig.USE_PLAY_BILLING` switches to the real implementation. The entitlement rules (pending never unlocks, unknown state never unlocks, other apps' products ignored) live in `EntitlementRules`, which is shared and tested.

**What I got wrong first:** I started on AGP 8.13 with the newest Compose BOM. The build failed, because Compose 1.13 needs AGP 9.1+ and compile SDK 37.1. I moved to AGP 9.4 with its built-in Kotlin support, and pinned the BOM to 2026.09.00 (Compose 1.12) so the project builds against the stable SDK 37.0 platform.

## Tests

51 JVM unit tests, run with `./gradlew testDebugUnitTest`.

| Area | What is covered |
|---|---|
| Vault (12) | save and reveal round trip, only ciphertext stored, tampered or empty blob gives `Corrupted` not a crash, invalid labels rejected before encryption, cipher and storage failures mapped to `Storage`, delete twice gives `NotFound` |
| Bridge parser (9) | valid requests, origin taken from WebView not the body, malformed JSON, unknown or missing method, hostile id, bad label, oversized message |
| Origin policy (3) | case and trailing slash, look-alike domains, http downgrade, `null` origin, refusing non-https config |
| Bridge ViewModel (9) | waits for approval, allow returns the secret, deny never leaks it, wrong origin refused without a prompt, second request refused while one is pending, labels-only reply |
| Custom Tabs (7) | state generation and URL building, state mismatch, missing state, no session, hostile result, single-use session |
| Billing (11) | pending does not unlock, purchased wins over pending, unknown state, other products ignored, what needs acknowledging, ViewModel goes from pending to active, failed and unknown purchases unlock nothing |

Not covered by unit tests: `KeystoreCipher` (it needs a real device's Keystore) and the Play Billing wrapper itself. I checked both by hand on an Android 16 emulator, along with the WebView bridge (allow, deny, unknown method, malformed JSON) and a forged versus a real Custom Tab callback.

## Run it

Needs JDK 17 and the Android SDK with platform 37.

```bash
./gradlew installDebug
```

Or open the folder in Android Studio and run `app`. No API keys or accounts needed.

To test the Custom Tab return path, tap "Open in Custom Tab", come back to the app, then run the command the screen shows, for example:

```bash
adb shell am start -d "vaultbridge://callback?state=<state from screen>&result=ok"
```

Checks that CI also runs:

```bash
./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug
```

## What I'd do next

- Require biometric or device-credential auth on the Keystore key (`setUserAuthenticationParameters`), so revealing a secret needs a fingerprint.
- Handle `KeyPermanentlyInvalidatedException` explicitly. Today it shows as `Corrupted`, and the user should get a clear "re-enter this secret" path instead.
- Host the test page so the Custom Tab flow returns on its own, without the adb step.
- Send purchase tokens to a backend that verifies them with the Play Developer API before granting access. The client trusts Play directly here.
- Remember allowed origins per site ("always allow"), with a screen to revoke them.
- Instrumented tests for the WebView bridge and the Keystore cipher.

## Licence

MIT
