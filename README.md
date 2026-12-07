<p align="center">
  <img src="app_icon.png" width="120" alt="Mic Tester icon" />
</p>

# Mic Tester

Android app for testing microphones. Pick a microphone from the list of all the microphones your phone detects, record a short clip, play it back. 

Intended to work with whatever audio input your phone can see (e.g., built-in mics, Bluetooth earbuds/headsets, USB-C mics, wired headsets, etc.). The device list updates on its own when you plug something in or pair a new device.

While recording, there's a waveform and a level meter so you can quickly tell whether the mic is picking anything up. You can also see per-device info like sample rates and channel counts if you need it.

## Building

Open in Android Studio and hit Run, or:

```
./gradlew assembleDebug
```

APK ends up in `app/build/outputs/apk/debug/`.

## Requirements

- Android 7.0+ (API 24)
- Grants `RECORD_AUDIO` at runtime (the app asks on first launch)
- On Android 12+, also asks for `BLUETOOTH_CONNECT` so it can list Bluetooth audio devices

## How it works

Recording uses `AudioRecord` at 44.1kHz mono 16-bit PCM. Playback uses `AudioTrack` in static mode. Everything stays in memory, nothing is written to disk.

UI is Jetpack Compose with Material 3. Single-activity, no libraries beyond the standard Compose/AndroidX stack.

## License

Provided as-is for personal use.
