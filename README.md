# Kinescope Player SDK for Android (Kotlin)

Android video player SDK by [Kinescope](https://kinescope.com/), with Google Widevine DRM, offline downloads, and an optional vertical video feed (Shorts). The player and Shorts feed are distributed as separate artifacts, so you can include only the components you need.

## Key features

- **DRM (Widevine)** — play DRM-protected Kinescope videos without additional DRM configuration. Supports VOD and DRM-protected live streams. DRM-protected live streams require Android 7.1 or later.
- **Offline downloads** — download videos at a selected quality for offline playback, including DRM-protected videos with an offline Widevine license. See [Offline downloads](docs/offline-downloads.md).
- **VOD and live streaming** — HLS and DASH playback. Live streams include a pre-live poster and scheduled start time, with a countdown during the final hour before the event.
- **Playback controls** — customizable controls, subtitles and captions search, Picture-in-Picture, and Google Cast.
- **Shorts** — an optional vertical video feed, distributed as a separate artifact.

## Installation

Ensure `mavenCentral()` is included in your project's repositories, then add the dependencies to your app module.

Kotlin DSL (`build.gradle.kts`):

```kotlin
// Player (includes offline downloads, DRM, Google Cast, and watermarks)
implementation("io.kinescope:kotlin-kinescope-player:0.1.23")

// Vertical Shorts feed (optional)
implementation("io.kinescope:kotlin-kinescope-shorts:0.1.23")
```

Groovy (`build.gradle`):

```groovy
implementation 'io.kinescope:kotlin-kinescope-player:0.1.23'
implementation 'io.kinescope:kotlin-kinescope-shorts:0.1.23' // optional
```

Published on **Maven Central** (`io.kinescope`). See [docs/installation.md](docs/installation.md).

---

## Documentation

### Getting started

| Topic | File |
|-------|------|
| Features | [docs/features.md](docs/features.md) |
| Installation | [docs/installation.md](docs/installation.md) |
| Quick start | [docs/quick-start.md](docs/quick-start.md) |
| Demo app | [docs/demo-app.md](docs/demo-app.md) |

### Player

| Topic | File |
|-------|------|
| Player options | [docs/player-options.md](docs/player-options.md) |
| Customization (poster, colours, custom button) | [docs/customization.md](docs/customization.md) |
| Live streaming | [docs/live.md](docs/live.md) |
| Local files and progressive streaming | [docs/local-playback.md](docs/local-playback.md) |
| Fullscreen playback | [docs/fullscreen.md](docs/fullscreen.md) |
| Picture-in-Picture | [docs/picture-in-picture.md](docs/picture-in-picture.md) |
| Google Cast | [docs/chromecast.md](docs/chromecast.md) |
| Android TV as a Google Cast receiver | [docs/android-tv.md](docs/android-tv.md) |
| Playback controls and gestures | [docs/player-chrome.md](docs/player-chrome.md) |
| Settings menu (quality, speed, audio, and subtitles) | [docs/settings-menu.md](docs/settings-menu.md) |
| Subtitles and captions search | [docs/subtitles-and-settings.md](docs/subtitles-and-settings.md) |
| Analytics | [docs/analytics.md](docs/analytics.md) |

### Offline downloads (with DRM)

| Topic | File |
|-------|------|
| Downloads, quality selection, and offline Widevine licenses | [docs/offline-downloads.md](docs/offline-downloads.md) |

### Kinescope API (`KinescopeApiHelper`)

| Topic | File |
|-------|------|
| Player settings management and project video catalog | [docs/dashboard-api.md](docs/dashboard-api.md) |

### Shorts (vertical feed)

| Topic | File |
|-------|------|
| Quick start and configuration | [kotlin-kinescope-shorts/QUICK_START.md](kotlin-kinescope-shorts/QUICK_START.md) |
| Library usage guide | [kotlin-kinescope-shorts/LIBRARY_USAGE_GUIDE.md](kotlin-kinescope-shorts/LIBRARY_USAGE_GUIDE.md) |
| Kinescope API (`KinescopeVideoProvider`) | [kotlin-kinescope-shorts/API_USAGE_GUIDE.md](kotlin-kinescope-shorts/API_USAGE_GUIDE.md) |
| API 404 troubleshooting | [kotlin-kinescope-shorts/API_TROUBLESHOOTING.md](kotlin-kinescope-shorts/API_TROUBLESHOOTING.md) |

### Changelog

See [CHANGELOG.md](CHANGELOG.md).
