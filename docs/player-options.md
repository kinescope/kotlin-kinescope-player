# Player options

`KinescopePlayerOptions` controls playback behaviour and player chrome.

| Option | Default | Description |
|--------|---------|-------------|
| `autoplay` | `false` | Start playback after `loadVideo` |
| `muted` | `false` | Mute audio |
| `loop` | `false` | Loop current video |
| `controls` | `true` | Show player controls |
| `playsinline` | `true` | Inline playback (no forced fullscreen) |
| `preload` | `"metadata"` | Preload strategy: `none`, `metadata`, `auto` |
| `quality` | `"auto"` | Default quality: `auto`, `audio`, or height in px |
| `pictureInPicture` | `true` | Show PiP button (Android 8+) |
| `fullscreen` | `true` | Show fullscreen button |
| `playbackRate` | `true` | Show playback speed in settings |
| `accentColor` | `"#6161FC"` | Accent colour for progress bar and initial play button |
| `showCastButton` | `false` | Show Chromecast button |
| `showChaptersButton` | `true` | Show chapters button when video has chapters |
| `showSubtitlesButton` | `false` | Show dedicated subtitles button in chrome |
| `showFullscreenButton` | `true` | Show fullscreen button |
| `showOptionsButton` | `true` | Show settings (gear) button |
| `showSeekBar` | `true` | Show seek bar |
| `showDuration` | `true` | Show current/total duration |
| `showPlayPauseButton` | `true` | Show play/pause control |
| `controlsHideTimeoutMs` | `3000` | Hide the controls after this many ms without interaction while the video plays; `0` keeps them until a tap |
| `showPlaybackSpeedInSettings` | `true` | Show playback speed in settings menu |
| `showAudioTracksInSettings` | `true` | Show audio track submenu when the stream has multiple tracks |
| `showAudioOnlyQualityInSettings` | `true` | Show audio-only quality option in settings |
| `videoScale` | `true` | Pinch-to-zoom on video and **Scale** item in settings (1×–5×) |
| `showDefaultPoster` | `true` | Built-in `default_poster` when the video has no poster URL |
| `showLiveAwaitingCover` | `true` | Built-in `live_awaiting_cover` while a live broadcast has not started |
| `drmAuthToken` | `null` | Authorization Backend token (`drmauthtoken`) sent with `{videoId}.json` on `loadVideo` |
| `externalId` | `null` | Your viewer ID sent with every analytics event (`externalid` in the web embed), see [Analytics](analytics.md) |
| `referer` | `https://kinescope.io/` | HTTP `Referer` for metadata / DRM requests (must match domain restrictions in the dashboard) |
| `startTime` | `null` | Start position in seconds on every `loadVideo` (`t` in the web embed). Ignored for live |
| `dnt` | `false` | Do not track: no analytics events are sent to Kinescope (`dnt`) |
| `autopause` | `false` | Pause this player when another `KinescopeVideoPlayer` in the app starts playing (`autopause`) |
| `header` | `true` | Show the video title and author (`header`). Shown only when `playerView.titleChromeEnabled` is also `true` |
| `background` | `false` | Background video (`background`): setting it to `true` turns on `autoplay`, `muted`, `loop` and turns off `controls` |
| `transparent` | `false` | Transparent backdrop instead of black (`transparent`) |
| `autofocus` | `false` | Request focus for the player view after the video loads (`autofocus`) — Android TV, D-pad, keyboards |
| `baseUrl` | `null` (`https://kinescope.io/`) | Host for `{videoId}.json` (`baseUrl`), e.g. your custom player domain |
| `userAgent` | `null` | `User-Agent` for video, subtitle and metadata requests |

Chrome icons (play, seek bar, PiP, fullscreen, …) vs settings popup items (Quality, Speed, …) are documented separately: [Player chrome](player-chrome.md), [Settings menu](settings-menu.md).

### Web embed parameters

The same parameters as in the web player embed. `disableFiles` maps to `showAttachments = false` (already the default on Android).

```kotlin
kinescopePlayer.kinescopePlayerOptions.apply {
    startTime = 90.0                       // t=90
    dnt = true                             // no analytics
    autopause = true                       // pause when another player starts
    header = false                         // no title / author
    transparent = true                     // no black backdrop
    baseUrl = "https://video.example.com"  // custom domain for {videoId}.json
    userAgent = "MyApp/1.0"
}
kinescopePlayer.loadVideo(videoId)
```

- **`background`** is a preset, not a mode: set it **before** `loadVideo` (and call `playerView.applyTemplateOptions()` if the view is already bound). Turning it off does not restore the previous `autoplay` / `muted` / `loop` / `controls`.
- **`transparent`**: before the first frame the video surface itself stays opaque with the default `SurfaceView`. For full transparency use the TextureView layout (`useTextureSurface`, see [Picture-in-Picture](picture-in-picture.md)). Applied by `playerView.applyTemplateOptions()`.
- **`baseUrl`, `userAgent`, `referer`** changed in the options are picked up on the next `loadVideo`. `baseUrl` without a scheme gets `https://`; a trailing `/` is added.
- **`startTime`** applies to every `loadVideo` of this player — reset it to `null` if the next video should start from the beginning.
- To start one video at a position, pass it to `loadVideo` instead of seeking after load: `kinescopePlayer.loadVideo(videoId, startPositionMs = 95_000, onSuccess = { kinescopePlayer.play() })`. Loading and then calling `seekTo` once the video is ready downloads (and, for DRM, decrypts) the beginning first and buffers a second time after the seek.

### Built-in posters

Both placeholders are **on by default**. Disable if you want an empty surface or your own art:

```kotlin
kinescopePlayer.kinescopePlayerOptions.apply {
    showDefaultPoster = false       // no default_poster fallback
    showLiveAwaitingCover = false   // no live_awaiting_cover before live starts
}
```

- `showDefaultPoster = false` — when metadata has no `poster.url`, nothing is shown (you can still call `showPoster(...)` yourself).
- `showLiveAwaitingCover = false` — `showLiveAwaitingCover()` becomes a no-op; see [Live](live.md).

### DRM Authorization Backend (`drmAuthToken`)

When video access is gated by a [Kinescope Authorization Backend](https://docs.kinescope.com/developer-guides/authorization-backend/), pass the same token you would put in the embed `?drmauthtoken=` query:

```kotlin
kinescopePlayer.kinescopePlayerOptions.drmAuthToken = userJwtOrId
kinescopePlayer.loadVideo(videoId)
```

The SDK appends `drmauthtoken` to the metadata request (`https://kinescope.io/{videoId}.json`). Kinescope puts it into the license URL, so every license request carries it and your backend is called for each one. Set the token **before** `loadVideo`. Reload the video after changing the token.

For DASH videos with DRM the license is requested as soon as the manifest is loaded, in parallel with the first segments, so a protected video starts about as fast as a clear one. The response time of your Authorization Backend adds to the start of every protected video.

If the video is also limited to specific domains in the dashboard, set a matching Referer (does not open embedding on other sites):

```kotlin
kinescopePlayer.setReferer("https://your-domain.com/")
```

### Settings icon quality badge

When playback resolution is **1080p or higher**, the settings button shows an **HD** or **4K** badge on the gear icon (including under **auto** quality, based on the current `videoSize`). Below 1080p the plain gear (`kinescope_ic_settings`) is used. No extra configuration is required.

> **Note.** If the Kinescope dashboard adds player settings that are not yet implemented in the SDK, they are ignored when a template is fetched and applied on the device.

## Apply changes at runtime

```kotlin
kinescopePlayer.applyPlaybackOptions()  // muted, loop on ExoPlayer
playerView.applyTemplateOptions()       // chrome, accent colour, default quality
```

Or refresh chrome only:

```kotlin
playerView.refreshPlayerChrome()
```

## Lifecycle

Bind the player to the Activity/Fragment lifecycle so playback pauses on `onStop` and resumes on `onStart` (skipped while PiP is active):

```kotlin
kinescopePlayer.bindLifecycle(
    lifecycle = lifecycle,
    isPipActive = { pipSession.isInPictureInPictureMode },
)
```

`onDestroy` calls `release()` automatically. Use `unbindLifecycle()` if you detach the player earlier.
