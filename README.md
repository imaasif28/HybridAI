# Hybrid On-Device & Cloud AI Assistant

## Setup
1. Create a Firebase project; enable **Firebase AI Logic** (Gemini Developer API).
2. Add the Android app (`com.example.hybridai`) and drop `google-services.json` into `app/`.
3. **App Check** (Firebase console): register Play Integrity for release; enable enforcement for Firebase AI Logic.
4. Debug builds: run once, copy the debug token from Logcat (`DebugAppCheckProvider`), register it in App Check > Apps > Manage debug tokens.
5. On-device: needs an AICore-capable device (e.g. recent Pixel/Samsung flagships). Others automatically use cloud.

## Flow
HybridRouter -> (Nano ready?) -> OnDeviceEngine
                              -> else/failure + cloud allowed -> CloudEngine
Sensitive prompt or "Local only" -> never touches cloud.

## Verify before shipping
- Library versions (genai-prompt is alpha; Firebase BoM; AGP/Kotlin).
- Model name in CloudEngine.
- ML Kit GenAI API signatures against current docs (generateContentStream overloads, DownloadStatus types).
