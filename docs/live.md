# Live

Kinescope supports Live mode. Call `setLiveState` on `KinescopePlayerView` to enable Live UI. Check whether the video is a live broadcast via `KinescopeVideo.isLive` — it is `true` for `type == "live"` or when the metadata has a `live` block (also while the broadcast has not started).

While the broadcast has not started yet, the player can show a default awaiting cover (`live_awaiting_cover` / Cover 1 design). It is **enabled by default**. Disable it if you prefer your own poster or no placeholder:

```kotlin
kinescopePlayer.kinescopePlayerOptions.showLiveAwaitingCover = false
```

Once the stream is ready, the seek bar shows **Live** / **В эфире** with a red indicator instead of elapsed time.

```kotlin
with(kinescopePlayer) {
    kinescopePlayerOptions.showLiveAwaitingCover = true // default; set false to skip

    loadVideo(liveId, onSuccess = { video ->
        if (video.isLive) {
            playerView.setLiveState()
            playerView.showLiveAwaitingCover()
        }
        play()
    }, onFailed = {
        it?.printStackTrace()
    })
}
```

## Broadcast start date

Show the scheduled live informer (bottom-left badge from the Player design) with the broadcast start date (ISO-8601). The value from event settings is in `KinescopeVideo.live.startsAt`. While the stream has not started, the informer replaces the buffering spinner and shows a countdown when the start is within an hour.

```kotlin
with(kinescopePlayer) {
    loadVideo(liveId, onSuccess = { video ->
        if (video.isLive) {
            playerView.setLiveState()
            playerView.showLiveAwaitingCover()
            video.live?.startsAt?.let { date ->
                playerView.showLiveStartDate(startDate = date)
            }
        }
        play()
    }, onFailed = {
        it?.printStackTrace()
    })
}
```

Hide the start date:

```kotlin
playerView.hideLiveStartDate()
```

## Protected live (DRM)

Live broadcasts are delivered over HLS only. A protected broadcast plays with Widevine automatically: the player takes `drm.widevine.licenseUrl` from the metadata, no extra code.

- **Android 7.1 (API 25) or newer.** The stream is encrypted with `cbcs`, which Widevine supports from 7.1. On older devices `loadVideo` calls `onFailed` with `KinescopeDrmNotSupportedException`; check in advance with `KinescopeVideoPlayer.isHlsWidevineSupported()`.
- **Screen capture is blocked.** Protected live is decoded with the secure decoder, so screenshots and screen recordings show a black frame. If the secure decoder cannot start on a device, the player falls back to the regular decoder so the broadcast still plays.
- **Use the default `SurfaceView`.** With `useTextureSurface = true` (see [Picture-in-Picture](picture-in-picture.md)) protected video is black on screen too.
- **Commercial DRM only.** Broadcasts with the `free` protection (ClearKey / `SAMPLE-AES` + `identity`) are not supported by Media3 and do not play.

```kotlin
kinescopePlayer.loadVideo(liveId, onSuccess = { /* … */ }, onFailed = { error ->
    if (error is KinescopeDrmNotSupportedException) {
        // show "Update Android to watch this broadcast"
    }
})
```
