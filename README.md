# Kinescope Player SDK for Android (Kotlin)

Android SDK for [Kinescope](https://kinescope.io/) video: player with offline downloads and DRM (Widevine), and a vertical Shorts feed — two separate artifacts, take only what you need.

## Key features

- **DRM (Widevine)** — DRM videos from Kinescope play out of the box, no extra code. Works for VOD and protected live broadcasts (live needs Android 7.1+).
- **Downloads, DRM included** — save a video in the chosen quality and watch it without internet. DRM videos get an offline Widevine license, so they stay protected offline. See [Offline downloads](docs/offline-downloads.md).
- **VOD and live** — HLS and DASH, live broadcasts with a waiting cover and start date.

## Installation

```groovy
// Player (+ offline downloads, DRM, Cast, server watermark)
implementation 'io.kinescope:kotlin-kinescope-player:0.1.23'

// Vertical Shorts feed (optional)
implementation 'io.kinescope:kotlin-kinescope-shorts:0.1.23'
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
| Live | [docs/live.md](docs/live.md) |
| Local / progressive playback | [docs/local-playback.md](docs/local-playback.md) |
| Fullscreen | [docs/fullscreen.md](docs/fullscreen.md) |
| Picture-in-Picture | [docs/picture-in-picture.md](docs/picture-in-picture.md) |
| Chromecast | [docs/chromecast.md](docs/chromecast.md) |
| Android TV (Cast to TV) | [docs/android-tv.md](docs/android-tv.md) |
| **Player chrome** (icons, seek bar, gestures) | [docs/player-chrome.md](docs/player-chrome.md) |
| **Settings menu** (gear → Quality, Speed, Audio…) | [docs/settings-menu.md](docs/settings-menu.md) |
| Subtitles & captions search | [docs/subtitles-and-settings.md](docs/subtitles-and-settings.md) |
| Analytics | [docs/analytics.md](docs/analytics.md) |

### Offline downloads (with DRM)

| Topic | File |
|-------|------|
| Download HLS/DASH in one quality, DRM videos with an offline Widevine license, offline playback | [docs/offline-downloads.md](docs/offline-downloads.md) |

### Kinescope API (`KinescopeApiHelper`)

| Topic | File |
|-------|------|
| Player settings saved in your Kinescope account: list, create, update, delete, apply to the player; video list for your project | [docs/dashboard-api.md](docs/dashboard-api.md) |

### Shorts (vertical feed)

| Topic | File |
|-------|------|
| Quick start + `KinescopeShortsConfig` / `KinescopeUiConfig` | [kotlin-kinescope-shorts/QUICK_START.md](kotlin-kinescope-shorts/QUICK_START.md) |
| Library usage guide | [kotlin-kinescope-shorts/LIBRARY_USAGE_GUIDE.md](kotlin-kinescope-shorts/LIBRARY_USAGE_GUIDE.md) |
| Kinescope API (`KinescopeVideoProvider`) | [kotlin-kinescope-shorts/API_USAGE_GUIDE.md](kotlin-kinescope-shorts/API_USAGE_GUIDE.md) |
| API 404 troubleshooting | [kotlin-kinescope-shorts/API_TROUBLESHOOTING.md](kotlin-kinescope-shorts/API_TROUBLESHOOTING.md) |

### Changelog

See [CHANGELOG.md](CHANGELOG.md).
