# Assiliano 3D integration spike

## Current implementation
- Android uses Jetpack Compose.
- The 3D renderer is SceneView backed by Filament.
- `Assiliano3DStage` is a separate composable; the existing chat screen is left intact.
- The stage expects a rigged GLB at `app/src/main/assets/models/assiliano.glb`.
- The stage is not wired into the home screen until a real character asset is available.

## Compatible toolchain selected
This project is on the AGP 8.x / Kotlin 2.x / JVM 17 line. SceneView 4.18.0 is selected because the current SceneView quickstart identifies it as the compatible release line for AGP 8.x, compileSdk 36, Kotlin 2.2 and JVM 17. Newer SceneView 4.63+ requires compileSdk 37, AGP 9.4+, Kotlin 2.3+ and JVM 21.

## Character asset requirements
The final GLB should include:
- A humanoid skeleton / armature.
- Idle animation (breathing / subtle body motion).
- Blink animation or blend shapes.
- Facial blend shapes for visemes / mouth movement if available.
- A neutral facial expression and a small set of expressive poses.
- Optimized textures and mesh for a mid-range Android phone.

## Acceptance gates
1. CI builds the app with SceneView.
2. A real GLB loads in the stage without crashing.
3. Idle animation runs smoothly on Huawei Y8p.
4. Voice playback and lip-sync are integrated only after the model's facial controls are confirmed.
5. Verify heat, memory use, frame pacing and battery impact on the physical phone.
6. Keep the existing chat screen available as a fallback.

A successful APK build alone does not mean the 3D character is complete.
