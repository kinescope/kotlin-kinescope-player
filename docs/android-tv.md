# Google Cast on Android TV

This page is about **casting** from your phone / tablet app to an Android TV (or another Google Cast device). The TV is a **Cast receiver**; the SDK does not run as a native Android TV app on the TV itself (see [Not supported](#not-supported)).

Casting works the same as for any Chromecast: integration, API and features are in [Chromecast (Google Cast)](chromecast.md). Below is only what is specific to Android TV.

Verified with **NVIDIA SHIELD** and the Kinescope custom Cast receiver.

## Requirements

1. Google Play services on the **sender** (phone / tablet).
2. A TV or box with **Google Cast** (Chromecast built-in, Android TV with Cast, SHIELD, etc.).
3. Phone and TV on the **same network** (multicast / mDNS must work).

## Common issues on Android TV

| Symptom | Likely cause |
|---------|--------------|
| Empty device picker | VPN on the TV box or the phone; guest Wi‑Fi / client isolation; different subnet. See [Chromecast → Troubleshooting](chromecast.md#troubleshooting-no-devices-in-the-picker) |
| Cast connects but splash / no video | Fixed in 0.1.18+ (manifest MIME / HLS fMP4 / DRM license routing) — use a current SDK |
| Cast works in YouTube but not in your app | Network is fine; check the receiver app id / Cast options |

## Not supported

- A native **Android TV / Leanback** app running on the TV
- D-pad-first player UI without a phone sender
- Casting from the Shorts feed (use the main player + `KinescopeCastSession`)
