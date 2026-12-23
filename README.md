# TRIPLE CAM

Native Android camera app that captures one high-quality master recording and exports three independently cropped MP4 files:

- 9:16 vertical
- 16:9 landscape
- 1:1 square

## Architecture
- Kotlin + AndroidX
- CameraX Preview and VideoCapture
- Media3 Transformer for post-recording crop/export
- MediaStore for saving finished videos to the Gallery
- Material 3 UI
- GitHub Actions debug APK build

## Important behavior
The app records one master source to avoid running three hardware video encoders simultaneously. After Stop, it exports three synchronized outputs. Export completion is shown in the UI. The three outputs are separate files, not three simultaneous camera sessions.

Actual recording quality, supported FPS, and export performance depend on device camera/codec capabilities and available storage.

## Build
Open this project in Android Studio, or use the GitHub Actions workflow at .github/workflows/android.yml to build a debug APK.
