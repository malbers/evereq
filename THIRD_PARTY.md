# Third-party material

| Component | Licence | Where |
|---|---|---|
| Albert Sans (Regular, Medium, SemiBold) | SIL Open Font License 1.1 | `app/src/main/assets/fonts/AlbertSans-*.ttf`, licence text `OFL-AlbertSans.txt` (converted from the WOFF2 files to TTF, glyphs unchanged) |
| Hanken Grotesk (variable font) | SIL Open Font License 1.1 | `app/src/main/assets/fonts/HankenGrotesk.ttf`, licence text `OFL-HankenGrotesk.txt` (no longer used since 1.0.3) |
| IBM Plex Mono (Regular, Medium) | SIL Open Font License 1.1 | `app/src/main/assets/fonts/IBMPlexMono-*.ttf`, licence text `OFL-IBMPlexMono.txt` |
| ZXing core 3.5.3 (com.google.zxing:core) | Apache License 2.0 | Gradle dependency, used only to draw the guided-entry QR code. https://github.com/zxing/zxing |

**AutoEq (github.com/jaakkopasanen/AutoEq), MIT licence, by Jaakko Pasanen and contributors.** Not bundled: the headphone lookup (1.0.4) downloads AutoEq's profile index (`results/INDEX.md`) and the one profile file you pick (`<headphone> ParametricEQ.txt`) from GitHub at the moment you ask, and turns it into an EQ config on your player. The measurements behind the profiles come from the sources named in the list (oratory1990, crinacle, Rtings and others); EverEQ only shows their names.

Hanken Grotesk and IBM Plex Mono come from the Google Fonts repository (github.com/google/fonts) and are bundled unmodified. Albert Sans is the same OFL family, bundled as TTF.

Test audiograms in the unit tests are made up. No real hearing data is in this repository.

No other third-party code or libraries are included. (AutoEq's data is downloaded on request, not included.) Unit tests use JUnit 4 and org.json at build time only.
