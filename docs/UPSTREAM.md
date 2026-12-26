# Upstream provenance

- Upstream: https://github.com/TweakerZ/skyrim-body-tool
- Base commit: `81ddca2e446155d29205230701df86f89f4bdc7d`
  (2026-11-19, "docs: note both APKs in the 0.1.3 release notes")
- Upstream license: GPL-3.0 (see `LICENSE`, copied unchanged)
- The upstream repository was archived (read-only) by its owner on
  2026-12-06; GPL-3.0 still permits using, modifying and redistributing it
  with source and credit, which this repository does.

Files taken from upstream, unchanged:

- `app/src/main/cpp/bs_build.cpp`, `bs_build.hpp`, `native-lib.cpp`,
  `CMakeLists.txt`
- `app/src/main/cpp/third_party/tinyxml2/` (tinyxml2 11.0.0, zlib)
- `LICENSE`, `THIRD_PARTY_NOTICES.md` (project name updated in the first line)

Vendored dependency:

- `app/src/main/cpp/third_party/nifly` — copy of https://github.com/ousnius/nifly
  at commit `40584be` (same as upstream; test fixtures excluded)

New in this repository:

- `app/src/main/java/com/skyrecom/le/BodySlideActivity.java` — standalone UI
- `app/src/main/java/com/bodyslide/android/NativeBridge.java` — Java JNI bridge
  matching the upstream native method signatures
- `app/src/main/AndroidManifest.xml`, launcher icon, `build.sh`

Any future change to the upstream native sources must be listed here with a
date and reason, per GPL-3.0 section 5(a) (prominent notices of modification).
