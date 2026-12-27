# klartext.

**Private, on-device AI for selected text and Android's digital-assistant gesture.** KlarText combines local language, speech-recognition, and speech-synthesis models with a Jetpack Compose interface. It has no accounts, analytics, or cloud inference.

## Features

- Translate, correct, explain, or rephrase text selected in another app.
- Download multiple Gemma LLM, STT, and TTS variants simultaneously with independent progress, or import a `.litertlm` file.
- Choose from three offline Whisper speech-to-text tiers: Tiny, Base, and Small.
- Choose from three offline Kokoro text-to-speech tiers with different model versions, precision, and voice sets.
- Use typed or push-to-talk conversations, stop generation while preserving partial results, and optionally enable model thinking.
- Use spoken assistant replies and talk-out-loud playback for Explain results.
- Optionally set KlarText as Android's digital assistant and use its rounded, bottom-half floating panel with a pill-shaped prompt, microphone, mute, setup, and close controls.
- Customize Material You colors, System/Light/Dark themes, AMOLED black, reduced motion, and speech rate.
- Keep screen capture and screen-context sharing disabled for assistant sessions.

## Voice models and language support

| Engine | Low | Mid | High |
| --- | --- | --- | --- |
| Speech to text | Whisper Tiny int8, about 104 MB | Whisper Base int8, about 161 MB | Whisper Small int8, about 375 MB |
| Text to speech | Kokoro v1.0 int8, about 157 MB | Kokoro v1.1 int8, about 183 MB | Kokoro v1.1 full precision, about 394 MB |

Downloads are approximate and include the runtime files, voices, tokens, and lexicons needed by the selected tier. Whisper models are multilingual. The Sherpa-ONNX Kokoro packages used by KlarText support **English and Chinese**. For other languages, KlarText can use an installed Android voice only when that voice is explicitly available offline; it never selects a network voice.

## Setup

1. Install the debug APK from the GitHub Actions artifact named `klartext-debug-apk`.
2. Open KlarText and tap one or more LLMs, STT models, or TTS models to download them simultaneously with independent progress. Each LLM is stored separately and can be selected later. Keep the app open during large downloads, or import a `.litertlm` file.
3. For voice features, download and select one speech-to-text model and one text-to-speech model, then grant microphone access.
4. Select text in another app and choose **klartext.**, or open the main app to test the local model.
5. To use the assistant gesture, tap **Set as digital assistant**, choose KlarText in Android's digital-assistant settings, invoke the gesture, then type a message or tap the microphone. Tap stop to cancel generation.

The digital-assistant role requires Android 10 or newer. Material You dynamic colors require Android 12 or newer. Thinking mode is off by default and can be enabled in Settings or from the Thinking chip. If a required offline model or voice is unavailable, KlarText shows an error instead of silently using a cloud service.

## Building

Requirements: JDK 17, Gradle 9.6, Android SDK 37.1, and AGP 9.5.

```bash
gradle lintDebug assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

The GitHub Actions workflow runs lint and builds the debug APK on pushes to `main`, pull requests, and manual dispatches, then uploads `klartext-debug-apk`.

## Privacy

- LLM inference runs locally with LiteRT-LM.
- Speech recognition runs locally with Sherpa-ONNX and the selected Whisper model.
- Spoken replies use the selected local Kokoro model or an explicitly offline Android voice for unsupported Kokoro languages.
- Internet access is used to download models, not to perform inference.
- Assistant screen capture and screen-context sharing are disabled.

## License

Apache 2.0; see [LICENSE](LICENSE). Gemma, Whisper, Kokoro, Sherpa-ONNX, and other model/runtime components are subject to their respective licenses.
