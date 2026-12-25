# Gallery

A fast, private, offline gallery for photos and videos on Android 11 and newer. It has no Internet permission.

## Features

- **Browse:** timeline, albums, folders, memories, search, trash, favorites and pins.
- **App lock:** fingerprint, face or screen lock. Lock immediately after leaving, or after 30 seconds to 30 minutes.
- **Privacy:** hidden items, hide the recent-apps preview, block screenshots.
- **Edit:** crop with 17 aspect options, 47 looks, one-tap auto enhance, light, colour and detail sliders, markup and blur; trim, cut and speed for videos.
- **Low-end phones:** a battery saver mode that uses less image memory and simpler motion (automatic on low-RAM devices).
- **Look and feel:** transition style and speed, 90/120 Hz, pure black dark theme, color palettes.
- **Viewer:** full brightness and keep-screen-on options.

## Get the APK

Open **Actions → Build APK**, pick the latest run and download `gallery-apks`. Use `arm64-v8a` for most phones,
`armeabi-v7a` for older 32-bit phones, or `universal` if unsure. Pushing a tag such as `v1.0.0` also creates a
GitHub release with the APKs.

### Keep the same signing key

Without your own key, every build is signed with a new one, and Android will not install it over an older build.
Create a key once, keep the file safe, and never commit it:

```sh
keytool -genkeypair -keystore gallery.keystore -alias gallery -keyalg RSA -keysize 3072 -validity 10000
base64 -w0 gallery.keystore
```

Add two repository secrets under **Settings → Secrets and variables → Actions**:
`SIGNING_KEYSTORE_BASE64` (the output of the second command) and `SIGNING_KEYSTORE_PASSWORD`.

## Build locally

See [BUILDING.md](application/BUILDING.md).

## License and credits

GPL-3.0-or-later, see [LICENSE](LICENSE). This is a modified version (December 2026) of the open-source gallery app
written by Mudlej; the original copyright notices are kept in [application/COPYRIGHT](application/COPYRIGHT).
