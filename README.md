# BodySlide LE Standalone (Android)

Standalone Android app that builds Skyrim Legendary Edition outfit/body/clothing
meshes from BodySlide presets on-device. It installs side-by-side with Skyrim
LE Android ports (package `com.cesar.bodyslide.le`) and opens directly on the
BodySlide screen — no game, no mod manager, just BodySlide.

> Unofficial fan tool. Skyrim and its assets belong to Bethesda Softworks.
> Not affiliated with Bethesda, the SkyRecom project, or the BodySlide authors.

## Credits — please read

This project exists because of other people's work, and it is published with
full credit and under the same license:

- **TweakerZ — [skyrim-body-tool](https://github.com/TweakerZ/skyrim-body-tool)**
  (Body Tool for Android, GPL-3.0). The native build core in
  `app/src/main/cpp/` (`bs_build.cpp`, `native-lib.cpp`) comes from that
  project, based on commit `81ddca2e446155d29205230701df86f89f4bdc7d`.
  Thank you for open-sourcing it.
- **Ousnius, Caliente and contributors —
  [BodySlide and Outfit Studio](https://github.com/ousnius/BodySlide-and-Outfit-Studio)**
  (GPL-3.0). The build pipeline semantics (slider sets, presets, morphs, zap
  sliders, weight variants, NIF output) follow that project.
- **Ousnius — [nifly](https://github.com/ousnius/nifly)** (GPL-3.0, vendored
  copy of commit `40584be`). NIF parsing, mesh manipulation and writing.
- **Lee Thomason — [tinyxml2](https://github.com/leethomason/tinyxml2)**
  11.0.0 (zlib license, vendored in `app/src/main/cpp/third_party/tinyxml2`).
  Full notice in `THIRD_PARTY_NOTICES.md`.
- **Cesar (cesarstimer)** — standalone packaging idea, testing on a POCO F7,
  and the bundled "Cesar 175" preset values.
- **Ren** — standalone UI/activity adaptation and build packaging.

See `CREDITS.md` and `THIRD_PARTY_NOTICES.md` for the complete list.

## What was changed from upstream

- New minimal Java UI (`BodySlideActivity`) that launches straight into the
  BodySlide screen in landscape, instead of the upstream Compose UI / Skyrim
  Mod Loader plugin entry.
- New package id `com.cesar.bodyslide.le` so it installs beside SkyRecom and
  other ports without replacing them.
- Folder auto-detection for common Skyrim LE Android layouts, plus a manual
  folder picker.
- Bundled "Cesar 175" preset values as a convenience default.
- The native core sources are included unchanged from upstream (see
  `docs/UPSTREAM.md`); if they ever diverge, the changes will be listed there.

## Requirements

- Android 9 (API 28) or newer, `arm64-v8a`.
- "All files access" permission (the app asks on first launch) — BodySlide
  projects and game data live on shared storage.
- A Skyrim LE BodySlide project folder (`CalienteTools/BodySlide` with
  `SliderSets`, `SliderPresets`, `SliderGroups`, `ShapeData`) from CBBE or a
  refit/outfit pack. No game assets are included in this repository or APK.

## Usage

1. Install the APK. It sits beside your Skyrim port; it replaces nothing.
2. Open **BodySlide LE**, grant all-files access when asked.
3. The app tries to find your game folder automatically; otherwise use
   **Escolher pasta** (Choose folder) and then **Escanear** (Scan).
4. Pick an outfit and preset, then **Build** one outfit at a time.
   (Batch Build is intentionally not the recommended path here.)
5. Since v2.0 the right panel shows a 3D preview (untextured) that updates
   as you move sliders; drag to rotate, pinch to zoom, **Frente/Lado/Reset**
   to frame it. **Salvar preset** stores your current slider values as a
   new preset in the list.

## Building

Requires JDK 17, Android SDK (platform 34, build-tools 35), NDK and CMake.

```bash
git clone --recursive <this-repo-url>
cd bodyslide-le-standalone
export ANDROID_SDK_ROOT=/path/to/Android/sdk
export JAVA_HOME=/path/to/jdk-17
./build.sh
```

`build.sh` compiles the Java UI, builds `libbodyslidecore.so` from
`app/src/main/cpp/` with the NDK/CMake, packages and zipaligns the APK, and
signs it if `KEYSTORE`, `KEYSTORE_PASS`, `KEY_ALIAS` and `KEY_PASS`
environment variables are set (otherwise it leaves an unsigned APK and says
so). Never commit a keystore or passwords.

## License

GNU General Public License v3.0 — see `LICENSE`. This is a derivative work of
GPL-3.0 projects listed above, so the full corresponding source is published
here, including the native core. If you redistribute the APK, you must also
provide this source (or a written offer for it) under the GPL-3.0 terms.

Yes, AI assistance was used in preparing the standalone adaptation.


## v2.1 — PT/EN language toggle

Tap **EN** (top, next to the title) to switch the whole UI to English; tap **PT** to switch back. The choice is remembered. APK: `bodyslide-le-standalone-v3.apk`, versionCode 3 / 2.1-language, SHA-256 `c0628872c5f642f97a0365ac1d8f923f242a9ab1f5de7140f1522431d42948f2`. Installs over v2.0 (same signature).
