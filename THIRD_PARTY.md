# Third-party material

| Component | Licence | Where |
|---|---|---|
| Hanken Grotesk (variable font) | SIL Open Font License 1.1 | `app/src/main/assets/fonts/HankenGrotesk.ttf`, licence text `OFL-HankenGrotesk.txt` |
| IBM Plex Mono (Regular, Medium) | SIL Open Font License 1.1 | `app/src/main/assets/fonts/IBMPlexMono-*.ttf`, licence text `OFL-IBMPlexMono.txt` |
| ZXing core 3.5.3 (com.google.zxing:core) | Apache License 2.0 | Gradle dependency, used only to draw the guided-entry QR code. https://github.com/zxing/zxing |

The fonts come from the Google Fonts repository (github.com/google/fonts) and are bundled unmodified.

Test audiograms in the unit tests are made up. No real hearing data is in this repository.

No other third-party code or libraries are included. Unit tests use JUnit 4 and org.json at build time only.
