# MiooDao (喵岛)

[简体中文](README.md) | **English**

[![Android CI](https://github.com/XZto502/Mioo_dao/actions/workflows/android-ci.yml/badge.svg)](https://github.com/XZto502/Mioo_dao/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/XZto502/Mioo_dao)](https://github.com/XZto502/Mioo_dao/releases)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen.svg)](https://developer.android.com/about/versions/oreo)
[![License: GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](LICENSE)

An open-source third-party Android client for **X-Island (`nmbxd.com`)**, written in Kotlin and Jetpack Compose with local caching and offline reading support.

---

## Features

- **Reading & Media**: Browse boards, timelines (with board filtering), and threads, with quote popups, inline quote previews, and a full-screen image viewer.
- **Posting & Tools**: Create threads and replies with automatic draft saving, kaomoji and dice panels, GIF upload compression, and a built-in doodle pad.
- **Organization & History**: Manage multiple cookies (including via the built-in user system WebView), local bookmarks, cloud feed folders (with thread pinning and update notifications), home-screen widgets, blocklists, and Browse / Reply / New Thread history.
- **Offline & Backup**: Download threads for offline reading with incremental updates, and export or restore local settings and bookmarks.
- **Appearance & Navigation**: Switch between Material 3 and Miuix UI styles, customize theme colors, schedule dark/light mode, toggle optional Liquid Glass effects, set a custom top bar background, and configure in-app swipe-back gestures.

---

## Tech Stack & Structure

- **UI**: Kotlin, Jetpack Compose, Material 3, Miuix, Haze
- **Architecture & Persistence**: MVVM + Repository, Hilt, Coroutines / Flow, Room, DataStore, WorkManager
- **Networking & Images**: Retrofit, OkHttp, Moshi, Coil

```text
Mioo_dao/
├── .github/workflows/          # GitHub Actions CI workflow
├── app/
│   ├── schemas/                # Exported Room database schemas
│   └── src/
│       ├── main/java/com/mioo/dao/
│       │   ├── data/           # API services, Room database, repositories, network diagnostics
│       │   ├── di/             # Hilt modules & database migrations
│       │   ├── notification/   # WorkManager workers & subscription notifications
│       │   ├── ui/             # Screens, ViewModels, shared components, themes
│       │   └── utils/          # Versioning, update verification, link parsing, image tools
│       └── test/java/com/mioo/dao/ # JVM unit tests
└── docs/                       # Maintenance, CI, and release channel docs
```

---

## Build & Test

Requirements: **JDK 17+**, **Android SDK 34** (`minSdk 26`).

```bash
git clone https://github.com/XZto502/Mioo_dao.git
cd Mioo_dao

# Run unit tests and Lint
./gradlew testDebugUnitTest
./gradlew lintDebug

# Build APK (Debug or parallel-installable Beta)
./gradlew assembleDebug
./gradlew assembleBeta
```

Prebuilt APKs are available on [GitHub Releases](https://github.com/XZto502/Mioo_dao/releases).

---

## Documentation

- [Architecture & Performance Notes](docs/architecture.md)
- [CI Workflow](docs/ci.md)
- [Release & Beta Update Channels](docs/update-channels.md)

---

## License

Licensed under the [GNU General Public License v3.0 (GPL v3)](LICENSE).

See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for notices on bundled third-party image assets.
