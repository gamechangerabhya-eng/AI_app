# AI Vastu Home Architect

An offline-first Android Compose application for editable, multi-floor residential floor plans with traditional Vastu preference analysis.

## Build

The supported build method is GitHub Actions. The workflow in `.github/workflows/android-build.yml` installs the Android SDK and JDK 17, runs unit tests, builds the debug APK, and uploads it as `AI-Vastu-Home-Architect-APK`.

The source can also be opened in Android Studio or VS Code. Local Android Studio/SDK installation is not required for source development.

No Ollama, Python backend, FastAPI server, cloud AI API, or API key is used.

## On-device AI provisioning

The app includes the official LiteRT-LM Android dependency and an `OnDeviceAIEngine`. It does not download or invent a model automatically. Place a compatible `.litertlm` model in:

`/data/data/com.aivastu.homearchitect/files/models/Gemma3-1B-IT.litertlm`

The model must be officially available in LiteRT-LM `.litertlm` format and licensed for redistribution/use. A suitable starting candidate is `litert-community/Gemma3-1B-IT`, but model compatibility and licensing must be verified in the app environment before distribution. All room geometry and validation remain deterministic and do not depend on the language model.

## Verification

- Unit tests cover prompt parsing, example dimensions, alternative generation, and overlap validation.
- 2D editing uses Android Canvas and an underlying geometry model.
- 3D visualization projects real room geometry; it is not a static image.
- Room projects are stored locally in Room SQLite.
- PNG, PDF, and JSON exports use Android MediaStore.

Vastu findings are traditional configurable design preferences, not scientific or regulatory certifications.
