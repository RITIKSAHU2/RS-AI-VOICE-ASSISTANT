# RS AI – Smart Voice Assistant

Premium Android voice assistant starter by RITIK APP STUDIO.

## Current starter features
- Premium dark dashboard with RS AI orb
- Tap-to-talk speech recognition using the Android speech recognizer
- Hindi text-to-speech response
- Assistant master toggle and a planned Hey RS toggle

## Build
Open with Android Studio or run:

```bash
gradle assembleDebug
```

The GitHub Actions workflow builds a debug APK on every push to `main` and on manual dispatch.

## Important limitations
- The Hey RS switch is currently a UI placeholder; continuous background wake-word detection is not implemented.
- Speech recognition may use the phone's installed speech service and may require internet.
- Voice identity verification, screen intelligence, background service, memory sync, and advanced AI are planned, not included in this starter.
