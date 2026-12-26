# KlarText

**Local AI popup for selected text on Android.** Select any text in any app, tap
**KlarText** in the text-selection menu, and a popup lets you:

- ð **Translate** it (15 target languages, auto-detected source language)
- âï¸ **Fix grammar & punctuation** (Rechtschreibung + Satzzeichen/Kommasetzung)
- ð **Explain** the meaning of a word or passage
- ð **Rephrase** it in a cleaner style

Everything runs **100% on-device** with a local Gemma model via
[LiteRT-MM](https://developers.google.com/edge/litert-lm/android). No account, no
cloud, no telemetry. Internet is needed **once**, to download the model.

## How it works

Android exposes `ACTION_PROCESS_TEXT`: apps that declare it show up in the
text-selection menu of every other app (the same mechanism "Translate" or
"Look up" use). KlarText registers such an activity, feeds the selected text
into a local Gemma model with a task-specific prompt, and streams the answer
into a small floating dialog. If the source app allows it, the result can even
be written back into the original text field ("Replace").

## Setup

1. Build the APK (see below) or download it from the repo's
   **Actions** tab (artifact `klartext-debug-apk`).
2. Install the APK (allow "unknown sources" for your browser/file manager).
3. Open KlarText once and download a model:
   - Tap **Download model** and paste a direct link to a `.litertlm` file.
   - Models are available on Hugging Face in the
     [`litert-community`](https://huggingface.co/litert-community) org
     (e.g. Gemma 3 1B IT for older phones, Gemma 4 E2B for 8 GB+ RAM devices).
   - Or use **Import model file** if you downloaded a `.litertlm` manually.
4. Done. Select text anywhere â **KlarText** â choose an action.

## Building

With Android Studio: open the project and press Run.

Without Android Studio, the included GitHub Actions workflow
(`.github/workflows/android.yml`) builds the APK automatically on every push
to `main` and uploads it as an artifact. You can also trigger it manually via
**Actions â Build APK â Run workflow**.

Command line (requires JDK 17 and Gradle 8.10+):

```bash
gradle assembleDebug
# â app/build/outputs/apk/debug/app-debug.apk
```

## Tips

- **Backend**: Settings lets you switch CPU â GPU. GPU is much faster on
  supported devices; if the app crashes on model load, switch back to CPU.
- **Model choice**: bigger = better quality but slower and more RAM. A 1Bâ4B
  quantized Gemma is a good starting point.
- **First popup after boot** takes a few seconds (model load); afterwards the
  model stays in memory.

## Project structure

```
app/src/main/java/dev/marlschu/klartext/
  ProcessTextActivity.kt   # the selection-menu popup
  MainActivity.kt         # one-time model setup
  SettingsActivity.kt     # language, backend, model deletion
  LlmEngine.kt            # LiteRT-LM engine wrapper
  ModelManager.kt         # download / import the .litertlm model
  Prompts.kt              # prompt templates per action
  Prefs.kt                # settings storage
```

## License

Apache 2.0 â see [LICENSE](LICENSE). Gemma models are subject to Google's
Gemma Terms of Use.
