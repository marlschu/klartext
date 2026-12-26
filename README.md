# KlarText

**Private, local AI for selected text and Android's digital-assistant gesture.** KlarText uses LiteRT-LM with Gemma models on-device. Inference, speech recognition, and spoken replies do not intentionally use cloud services.

## Features

- Translate, fix grammar, explain, or rephrase selected text from any app.
- Material You and Material 3 Expressive UI built with Jetpack Compose.
- Model catalog with immediate downloads, progress, and `.litertlm` import.
- Gemma 4 E4B GPU recommended for the Pixel 10 Pro with 16 GB RAM; E4B CPU and E2B variants are also available.
- Optional Android digital-assistant integration with a Compose voice overlay.
- Strict offline voice setup: Android 12+ on-device speech recognition and an offline TTS voice are required. KlarText does not fall back to network recognition or network TTS.
- Screen capture and screen-context sharing are disabled for the assistant.

## Setup

1. Build or download the debug APK from the Actions artifact `klartext-debug-apk`.
2. Install it and open KlarText.
3. Tap a model to begin downloading it immediately. Keep KlarText open during the large download, or import a `.litertlm` file.
4. Select text in another app and choose **KlarText**, or open **Settings** to change language and backend.
5. For voice assistant use:
   - Allow microphone access in KlarText.
   - Tap **Set as digital assistant** and approve Android's role request.
   - Confirm that Android reports on-device speech recognition and offline text-to-speech as available.
   - Invoke Android's assistant gesture and tap the microphone.

Android must provide an on-device recognition service and an offline TTS voice. If either is missing, install or enable the appropriate offline component in Android settings. KlarText will show an error rather than silently using a network service.

## Building

Requirements: JDK 17, Gradle 9.6, Android SDK 37.1, and AGP 9.5.

```bash
gradle assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

The GitHub Actions workflow builds on pushes to `main`, pull requests, and manual dispatches, then uploads `klartext-debug-apk`.

## Privacy

Model files are downloaded once from Hugging Face. LLM inference runs locally with LiteRT-LM. Voice recognition uses Android's explicitly on-device recognizer, and spoken replies select only TTS voices that do not require a network connection. KlarText has no accounts, analytics, or cloud inference.

## License

Apache 2.0; see [LICENSE](LICENSE). Gemma models are subject to their respective model licenses.
