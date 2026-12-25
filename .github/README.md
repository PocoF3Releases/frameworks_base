# frameworks/base for the POCO F3

The Android framework and System UI from Evolution X, with eight changes on top. We use it for the POCO F3, Redmi K40 and Mi 11X (alioth, Snapdragon 870). It adds smoother screen recording and fixes problems with the camera and the flashlight.

[Build guide](https://github.com/PocoF3Releases) · [Telegram](https://t.me/PocoF3_Updates) · [Project notes](https://github.com/PocoF3Releases/Agents.md)

## What is different here

**Screen recorder**

- **Record at maximum FPS.** A new switch matches the recording to the refresh rate of the screen, up to what the video encoder and decoder support. Without it, the built-in recorder stops at 30 fps. "Lower quality" turns it off.
- **No blur while recording.** System UI blur costs frames, so it is off during a recording and returns afterwards. The switch "Keep blur effects" leaves it on.
- **Longer recordings at high frame rates.** The 5 GB limit grows with the frame rate, to 10 GB at 120 fps. Before, a 120 fps recording ended after about half the time.
- **Failed recordings end properly.** If the recorder cannot start, System UI no longer shows a recording that does not exist.
- The new options are translated.

**Camera and flashlight**

- **The flashlight recovers.** If the camera service is busy or was restarted, System UI looks for the flash again and retries once after 1.5 seconds. Your brightness is kept, and a newer tap cancels the retry.
- **Xiaomi Camera can reprocess photos.** Android now accepts the extra input sizes that a Xiaomi camera driver lists in `xiaomi.scaler.availableStreamConfigurations`. Without this, it rejects the camera session with an error.

**Under the hood**

- Removing a task listener needs the same permission as adding one.
- The fingerprint and lock screen service tests match the current framework methods again.

## Use it

Checkout path `frameworks/base`, branch `aosp-17`. In a synced Evolution X tree:

```sh
cd frameworks/base
git fetch https://github.com/PocoF3Releases/frameworks_base aosp-17
git checkout FETCH_HEAD
```

The [organization page](https://github.com/PocoF3Releases) has the full steps.

## Take a single fix

For another device, run the `git fetch` above, then `git cherry-pick` the commit. Both recorder features are off until your System UI overlay turns them on.

| Change | Commit | Set in the overlay |
| --- | --- | --- |
| Maximum FPS | [`f98c483d046c`](https://github.com/PocoF3Releases/frameworks_base/commit/f98c483d046cfbaf713d8b42e6c67b0d91285233) | `config_screenRecorderHighRefreshRate` = `true` |
| No blur while recording | [`926d6256c474`](https://github.com/PocoF3Releases/frameworks_base/commit/926d6256c4748dd0db6b57112fb75e7c1bbfdc7d) | `config_screenRecorderDisableBlur` = `true` |
| Translations for both | [`1865f4fae52f`](https://github.com/PocoF3Releases/frameworks_base/commit/1865f4fae52f04055a963fac57ae5fcb6778c335) | Nothing |
| Larger size limit | [`19b0c3c73201`](https://github.com/PocoF3Releases/frameworks_base/commit/19b0c3c7320167005de5bdd42f476c5cf647f810) | Nothing |
| Flashlight recovery | [`5540fe0847f5`](https://github.com/PocoF3Releases/frameworks_base/commit/5540fe0847f5d3b56c4bda0572b7491889109c11) | Nothing |
| Xiaomi camera inputs | [`c5e23bae6b7e`](https://github.com/PocoF3Releases/frameworks_base/commit/c5e23bae6b7e72385534be44372cc6cb2c643143) | Nothing |

Pick the four recorder commits in the order shown. With maximum FPS switched off, `config_screenRecorderMaxFramerate` limits the frame rate. Our [overlay](https://github.com/PocoF3Releases/device_xiaomi_alioth/blob/aosp-17/rro_overlays/SystemUIOverlayDevice/res/values/config.xml) sets it to 60.

## Credits

Based on [Evolution X frameworks_base](https://github.com/Evolution-X/frameworks_base), branch `cnb-q2`. The flashlight recovery is by Marco Telesca, adapted from LineageOS change 494211. The Xiaomi camera inputs are by Ivan Martynov. License: Apache 2.0, see [NOTICE](../NOTICE).
