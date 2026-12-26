# Release notes

## v2.0 — Preview 3D

Adds a PC-BodySlide-style 3D preview to the standalone app, confirmed
working on Cesar's POCO F7 (screenshot 2026-12-26).

- Two-panel landscape screen: controls | OpenGL preview (untextured,
  skin-tone body, colored outfit pieces)
- Drag to rotate, pinch to zoom, Frente / Lado / Reset buttons
- Preview updates when sliders, preset, outfit or BIG/SMALL change, using
  the exact same morph path as Build (`previewMesh` in the native core,
  shared `prepareSet`) — what you see is the geometry Build writes
- New "Salvar preset" button: saves current BIG+SMALL values as
  `SliderPresets/Cesar-<name>.xml` and adds it to the preset list
- Package `com.cesar.bodyslide.le`, versionCode 2, versionName 2.0-preview;
  same signing certificate as v1.0, installs over it keeping permission
  and folder choice

SHA-256 of the v2 APK (`bodyslide-le-standalone-v2.apk`):
`7435c740474bc2d0d592382c9ad89a857e4fe4bebd104a0ad18cd636f9a95aac`

## v1.0 — BodySlide LE Standalone

First standalone release: a BodySlide-only APK that installs beside SkyRecom
(or any Skyrim LE Android port) and opens directly on the BodySlide screen.

- Package `com.cesar.bodyslide.le`, versionCode 1, versionName 1.0
- Android 9+ (API 28), arm64-v8a, landscape
- Folder auto-detection + manual picker; scan; build outfits one by one
- Bundled "Cesar 175" preset values
- Native build core from TweakerZ/skyrim-body-tool (GPL-3.0), full source in
  this repository — see `CREDITS.md`, `THIRD_PARTY_NOTICES.md`,
  `docs/UPSTREAM.md` and `LICENSE`

SHA-256 of the v1 APK as first delivered for testing:
`b0be6bb1c0a2473f2a5d2b5f69547e57045927e1c9cbd6de4391e82bec8a3095`
(`bodyslide-le-standalone-v1.apk`). If the release APK is rebuilt from this
source, update this hash to match the published file.

Candidate until tested on device: first launch permission flow, folder scan
and an outfit build should be confirmed before calling the release final.


## v2.1 — PT/EN language toggle

Tap **EN** (top, next to the title) to switch the whole UI to English; tap **PT** to switch back. The choice is remembered. APK: `bodyslide-le-standalone-v3.apk`, versionCode 3 / 2.1-language, SHA-256 `c0628872c5f642f97a0365ac1d8f923f242a9ab1f5de7140f1522431d42948f2`. Installs over v2.0 (same signature).
