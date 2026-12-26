# Credits

BodySlide LE Standalone is a derivative work. Credit where it is due:

| Project | Author(s) | License | What we use |
|---|---|---|---|
| [skyrim-body-tool](https://github.com/TweakerZ/skyrim-body-tool) (Body Tool, Android) | TweakerZ | GPL-3.0 | Native build core (`app/src/main/cpp/bs_build.cpp`, `native-lib.cpp`, CMake setup), based on commit `81ddca2e446155d29205230701df86f89f4bdc7d` |
| [BodySlide and Outfit Studio](https://github.com/ousnius/BodySlide-and-Outfit-Studio) | Ousnius, Caliente and contributors | GPL-3.0 | Build-pipeline semantics: slider sets/presets, morph application, zap handling, weight variants, output naming |
| [nifly](https://github.com/ousnius/nifly) | Ousnius | GPL-3.0 | NIF parsing/manipulation/writing (vendored copy of commit `40584be`) |
| [tinyxml2](https://github.com/leethomason/tinyxml2) 11.0.0 | Lee Thomason | zlib | XML parsing (vendored; notice in `THIRD_PARTY_NOTICES.md`) |

People:

- **Cesar (cesarstimer)** — requested and tested the standalone app, provided
  the "Cesar 175" preset values, and insisted the credits be published
  correctly.
- **Ren** — standalone UI/activity adaptation, packaging and release prep.

Not affiliated with Bethesda Softworks, SkyRecom, or the authors above.
Skyrim and its assets belong to Bethesda Softworks. No game assets, CBBE
assets, or outfit assets are redistributed in this repository or the APK;
CBBE/refit projects were only used locally for testing.
