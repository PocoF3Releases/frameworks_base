# frameworks/base for the POCO F3

The Android framework and System UI from Synkaeon, with a few changes on top. We use it for the POCO F3, Redmi K40 and Mi 11X (alioth, Snapdragon 870). It fixes problems with the camera and the flashlight. Our screen recorder options are part of Synkaeon now.

[Build guide](https://github.com/PocoF3Releases) · [Telegram](https://t.me/PocoF3_Updates) · [Project notes](https://github.com/PocoF3Releases/Agents.md)

## What is different here

**Camera and flashlight**

- **The flashlight recovers.** If the camera service is busy or was restarted, System UI looks for the flash again and retries once after 1.5 seconds. Your brightness is kept, and a newer tap cancels the retry.
- **Xiaomi Camera can reprocess photos.** Android now accepts the extra input sizes that a Xiaomi camera driver lists in `xiaomi.scaler.availableStreamConfigurations`. Without this, it rejects the camera session with an error.

**Under the hood**

- Removing a task listener needs the same permission as adding one.
- The fingerprint and lock screen service tests match the current framework methods again.

## Use it

Checkout path `frameworks/base`, branch `aosp-17`. In a synced Synkaeon tree:

```sh
cd frameworks/base
git fetch https://github.com/PocoF3Releases/frameworks_base aosp-17
git checkout FETCH_HEAD
```

The [organization page](https://github.com/PocoF3Releases) has the full steps.

## Take a single fix

For another device, run the `git fetch` above, then pick the commit by its title: `git cherry-pick 'FETCH_HEAD^{/^TITLE}'`.

| Change | Commit | Set in the overlay |
| --- | --- | --- |
| Flashlight recovery | `SystemUI: Recover torch requests after transient camera HAL failures` | Nothing |
| Xiaomi camera inputs | `Camera2: Support Xiaomi vendor reprocess input configurations` | Nothing |

## Credits

Based on [Synkaeon frameworks_base](https://github.com/Synkaeon/frameworks_base), branch `cnb`. The flashlight recovery is by Marco Telesca, adapted from LineageOS change 494211. The Xiaomi camera inputs are by johnmart19. License: Apache 2.0, see [NOTICE](../NOTICE).
