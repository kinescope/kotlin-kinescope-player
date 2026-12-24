# Fullscreen

Fullscreen is implemented on the app side by switching the active `KinescopePlayerView`.

**1.** Add to `configChanges` in your Activity manifest:

```xml
<activity android:name=".YourActivity"
    android:configChanges="orientation|screenSize|screenLayout|layoutDirection|smallestScreenSize" />
```

**2.** Switch target view and window flags:

```kotlin
private fun setFullscreen(fullscreen: Boolean) {
    if (fullscreen) {
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        KinescopePlayerView.switchTargetView(playerView, fullscreenPlayerView, kinescopePlayer)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT) {
            window.decorView.systemUiVisibility =
                (View.SYSTEM_UI_FLAG_FULLSCREEN
                    and View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION)
        } else {
            window.decorView.systemUiVisibility =
                (View.SYSTEM_UI_FLAG_FULLSCREEN
                    and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION)
        }
        KinescopePlayerView.switchTargetView(fullscreenPlayerView, playerView, kinescopePlayer)
    }
}
```

**3.** Wire the fullscreen button and content-aware screen orientation:

```kotlin
val orientationController = KinescopeContentOrientationController(
    activity = this,
    playerViews = { listOf(playerView, fullscreenPlayerView) },
)
orientationController.attach()

playerView.onFullscreenButtonCallback = {
    // … toggle fullscreen UI …
    orientationController.setFullscreen(isVideoFullscreen)
}
```

Portrait / vertical videos stay in portrait (including fullscreen). Landscape videos still rotate to landscape when fullscreen. Prefer this over hard-coding `SCREEN_ORIENTATION_LANDSCAPE`.

`switchTargetView` preserves playback state, track selection, analytics, subtitle overlay state, and content orientation across views.

For a portrait video the screen does not turn, so `switchTargetView` crossfades the new view in (200 ms). Change the duration with `KinescopePlayerView.portraitSwitchCrossfadeMs`; `0` switches at once.

If you use [`useTextureSurface`](picture-in-picture.md) (Smooth PiP transition with TextureView) for smooth PiP, apply the same flag when creating both inline and fullscreen player views.

## Fullscreen on rotate

Turning the phone to landscape opens fullscreen for a landscape video, and turning it back to portrait leaves fullscreen. On by default while the fullscreen button is shown — the controller calls your fullscreen button callback (`onFullscreenButtonCallback`, the same code as the button), so the setup in step 3 is enough.

```kotlin
orientationController.fullscreenOnRotate = null  // default: only while the fullscreen button is shown
orientationController.fullscreenOnRotate = true  // always, also without the button or the controls
orientationController.fullscreenOnRotate = false // never
```

| `fullscreenOnRotate` | Turning to landscape |
| --- | --- |
| `null` (default) | opens fullscreen while the fullscreen button is shown (`controls`, `fullscreen`, `showFullscreenButton`) |
| `true` | opens fullscreen, also without the button or the controls |
| `false` | never opens fullscreen |

How rotation behaves:

- a portrait video stays inline
- turning back to portrait leaves fullscreen whatever the setting is, so a player without controls is never stuck there
- after leaving fullscreen by the button with the phone still in landscape, turning to landscape opens it again only after the phone has been upright
- with the system auto-rotate off nothing happens; set `respectSystemRotationLock = false` to rotate anyway
- rotation is ignored in Picture-in-Picture
- works while the Activity is locked to portrait: the device angle comes from `OrientationEventListener`

To switch in your own way instead of the button callback, set `onRotateFullscreenRequest`. The controller only asks; the host switches views and then calls `orientationController.setFullscreen(...)`, as with the button:

```kotlin
orientationController.onRotateFullscreenRequest = { enter ->
    if (enter != isVideoFullscreen) toggleFullscreen()
}
```

Hide the fullscreen button via options:

```kotlin
kinescopePlayer.kinescopePlayerOptions.showFullscreenButton = false
playerView.applyTemplateOptions()
```

With the button hidden, rotation follows `fullscreenOnRotate`: unset (`null`) it is off, `true` keeps it on.
