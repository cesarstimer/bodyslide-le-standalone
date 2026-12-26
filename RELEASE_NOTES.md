# Release notes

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
