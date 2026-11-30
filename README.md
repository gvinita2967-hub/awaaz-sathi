# Awaaz-Saathi (Android starter prototype)

A native Android starter project with a C++ JNI command classifier and Kotlin Android integration.

## Requirements
- Android Studio with Android SDK 35
- Android NDK and CMake (install from Tools > SDK Manager > SDK Tools)
- JDK 17
- Gradle 8.9 (pinned in `gradle/wrapper/gradle-wrapper.properties`)
- Android Gradle Plugin 8.7.3 and Kotlin 2.0.21
- A physical Android phone is recommended for microphone and speech tests

## Build
1. Extract the ZIP and open the `Awaaz-Saathi` folder in Android Studio.
2. In **Settings > Build, Execution, Deployment > Build Tools > Gradle**, set **Gradle JDK** to **JDK 17** and select **Use Gradle from: gradle-wrapper.properties** (Gradle 8.9).
3. Allow Gradle sync. Install Android SDK 35, NDK, and CMake from **Tools > SDK Manager** if prompted.
4. Connect an Android 10+ phone, enable USB debugging, and press Run.
5. Grant microphone permission. Grant notifications permission when requested.
6. Tap **START LISTENING** while the app is visible. Keep the persistent notification visible.
7. Say "Hello", then try "Open YouTube", "What time is it?", "What is today's date?", or "Search for ...".

## Current prototype scope
- Android minimum SDK 29 (Android 10); target SDK 35.
- Accessible high-contrast, large-button interface.
- User-started microphone foreground service and persistent notification.
- Speech recognition loop with on-device recognition where Android reports it available; otherwise uses the installed system recognition service.
- Hindi, English (India), and Marathi language preference selector.
- "Hello" activation using recognized speech text.
- Basic app launching, web search, time/date announcements.
- Image text extraction using ML Kit Latin text recognition.
- Native C++ command classification via JNI.

## Important limitations — read before real-world use
This is a development prototype, not a production-ready assistive product.

1. **Wake word is not yet locally detected by the C++ engine.** The prototype asks Android's SpeechRecognizer for speech and checks whether its transcript contains "Hello". The installed recognition provider may process audio online. This is not the privacy-preserving, always-on local wake-word design requested. Replace this stage with a licensed/local keyword-spotting model (for example, a suitably configured open-source KWS model) and run it on audio frames in the native engine.
2. Android SpeechRecognizer is not designed as a guaranteed continuous always-on recognition API. It may stop, fail, or be killed by the OS or OEM battery management. Do not advertise uninterrupted operation.
3. Background microphone services must be started while the activity is visible and microphone permission is granted. Android 14+ additionally enforces the microphone foreground-service permission/type. The app cannot silently restart microphone capture at boot.
4. Mixed Hindi-English-Marathi recognition quality depends on the device's installed recognition provider and downloaded language models. The language selector chooses one recognition locale at a time; true code-switching requires a multilingual model/provider.
5. OCR in this starter uses Latin-script ML Kit recognition. Add Devanagari text-recognition support/model for Hindi and Marathi before claiming those scripts are supported by OCR.
6. Reminder scheduling is not implemented in this starter build; it remains a planned feature.
7. The speech recognition service may use network audio. Review the selected provider's privacy policy. This project does not save transcripts intentionally.
8. Test TalkBack, large fonts, screen readers, low-end devices, OEM battery settings, noisy environments, and permission revocation before deployment.

## Suggested production roadmap
- Integrate a local wake-word model for "Hello" with false-activation tests.
- Add VAD/noise suppression and a local multilingual Hindi/English/Marathi command model.
- Add confirmation flows for calls, messages, payments, deletion, and other sensitive actions.
- Add robust reminder scheduling and accessible notification actions.
- Add Devanagari OCR, image capture flow, and user-consented privacy controls.
- Test across Android 10–16 devices and multiple manufacturers.

## Gradle / JVM compatibility fix

The app module is configured to compile both Java and Kotlin bytecode for JVM 17.
Use JDK 17 as the Gradle JDK in Android Studio (Settings > Build, Execution,
Deployment > Build Tools > Gradle > Gradle JDK). The project uses Gradle 8.9,
Android Gradle Plugin 8.7.3, and Kotlin 2.0.21.

After opening the project, select **Sync Project with Gradle Files**, then
**Build > Clean Project**, followed by **Build > Rebuild Project**.

Note: this archive includes `gradle-wrapper.properties`, but does not include
the Gradle wrapper scripts or wrapper JAR. Open it through Android Studio's
Open Project flow and let Android Studio use/download the configured Gradle
8.9 distribution. A full Android build has not been run in this environment.
