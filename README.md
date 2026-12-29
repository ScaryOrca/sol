# sol

**sol** (ScaryOrca's Launcher) is my personal launcher. It does very little, but
it's the only launcher that works exactly how I want it to work. Only tested on
the latest GrapheneOS.

## Features

- A sensible dock and app drawer
- Hide apps
- Change app icons
- Change app labels

## Build

```bash
./gradlew assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press Home and choose **Kotlin Launcher**, or open the launcher, long-press the home screen, and use **Set as default launcher**.
