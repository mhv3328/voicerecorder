# Voice Recorder (Android)

A transparent, on-device audio recorder:

- **Records from the microphone** via a foreground service that always shows a
  persistent "Recording in progress" notification — recording is never hidden.
- **Encrypts every recording at rest** with a hardware-backed AES-256-GCM key
  from the Android Keystore (Jetpack Security). Plaintext audio only ever exists
  as a short-lived temp file during capture/playback, then it's deleted.
- **Locks the recordings** behind your fingerprint or device PIN/pattern/password
  (BiometricPrompt + device credential). The app never stores or checks a
  password itself — the OS keyguard does.
- **Enable/disable toggle** on the home screen controls whether recording is
  allowed.

## Build & run

1. Open the `VoiceRecorder/` folder in **Android Studio** (Hedgehog or newer).
   It will sync Gradle and generate the Gradle wrapper automatically.
   - Or, with a local Gradle install: `gradle wrapper` then `./gradlew assembleDebug`.
2. Create `local.properties` in the project root pointing at your SDK, e.g.
   `sdk.dir=/Users/you/Library/Android/sdk` (Android Studio writes this for you).
3. Run on a device/emulator with **Android 8.0 (API 26) or newer**.
4. Grant the microphone and notification permissions when prompted.

## Important limitations (please read)

- **This records microphone audio, not the telephony call stream.** Since
  Android 10, third-party apps cannot access call audio. During a phone call,
  this app captures the conversation only if the call is on **speakerphone**.
  There is no supported way around this on stock Android without being a
  system/privileged app, and the Play Store prohibits call-recording apps that
  try to work around it.
- **Consent/notification laws vary by place.** Recording a conversation can be
  restricted depending on where you and the other party are. This app keeps
  recording visible (ongoing notification) by design; make sure your use is
  lawful and that the other party is aware where that's required.

## Project layout

```
app/src/main/java/com/example/voicerecorder/
  MainActivity.kt        UI: toggle, record/stop, unlock, playback list
  RecordingService.kt    Foreground mic recording + encrypt-on-stop
  CryptoManager.kt       EncryptedFile (Keystore AES-256-GCM) storage
  AuthManager.kt         BiometricPrompt / device-credential unlock
  Prefs.kt               EncryptedSharedPreferences for the enable toggle
  RecordingsAdapter.kt   RecyclerView list of saved recordings
app/src/main/res/         layouts, strings, theme, launcher icon
```
