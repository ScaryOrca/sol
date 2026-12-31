# sol

[![Build & Test](https://github.com/ScaryOrca/sol/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/ScaryOrca/sol/actions/workflows/ci.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**sol** (ScaryOrca's Launcher) is my personal launcher. It does very little, but
it's the only launcher that works exactly how I want it to work. Only tested on
the latest GrapheneOS.

## Features

- A sensible dock and app drawer
- Hide apps
- Change app icons
- Change app labels

## Screenshots

<p align="center">
  <img src="docs/screenshots/screenshot-1.png" alt="sol home screen" width="260">
  <img src="docs/screenshots/screenshot-2.png" alt="sol app drawer" width="260">
</p>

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

Then press Home and choose **sol**, or open the launcher, long-press the home screen, and use **Set as default launcher**.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ScaryOrca/sol"><img src="docs/obtainium-badge.png" alt="Add sol to Obtainium" width="180" height="70"></a>

## Releases

Pushing a tag like `v0.1.0` runs the Release workflow, builds a release APK, and
publishes it on GitHub with a SHA-256 checksum.

For consistent release signing, add these repository secrets (Settings → Secrets
and variables → Actions):

- `SIGNING_KEYSTORE_BASE64` — base64-encoded release keystore (`.jks`)
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Generate a keystore and its base64 value with:

```bash
keytool -genkeypair -v -keystore sol-release.jks -alias sol \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 sol-release.jks
```

If `SIGNING_KEYSTORE_BASE64` is not set, the workflow falls back to debug signing
so releases still build, but updates built from different runs will not install
over each other.
