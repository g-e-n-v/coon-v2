# Lexend

The application bundles the upstream, unmodified static TrueType fonts at weights
300 (Light), 400 (Regular), and 500 (Medium). No font service is required. These
fonts contain Latin, extended Latin, and Vietnamese characters, including the
combining marks needed by decomposed Vietnamese text. The static TrueType format
is suitable for the Android 9 / API 28 target.

Source: <https://github.com/googlefonts/lexend>, font version 1.008. The repository
was discovered from the installed `@fontsource-variable/lexend` package metadata.
Its split WOFF2 files omit some combining-mark character mappings; the complete
upstream TTF files retain them, so the application uses those rather than
converting or merging the web subsets.

| Bundled resource | Upstream file | Git blob | SHA-256 |
|---|---|---|---|
| lexend_light.ttf | <https://raw.githubusercontent.com/googlefonts/lexend/main/fonts/lexend/ttf/Lexend-Light.ttf> | 05203fe9ee82f61201618fd8ae7652ce5fb88ed0 | 07bf6dcb02fed0e414b268695c54089b9081aae30887da49fec61a60942ca567 |
| lexend_regular.ttf | <https://raw.githubusercontent.com/googlefonts/lexend/main/fonts/lexend/ttf/Lexend-Regular.ttf> | bbc895f0e5260a388d146aa693a1a7bca9a03a01 | e2082c28389e9871d5d77ae9163d5c0c1c259fe39bdac91f73d56a600b61f60f |
| lexend_medium.ttf | <https://raw.githubusercontent.com/googlefonts/lexend/main/fonts/lexend/ttf/Lexend-Medium.ttf> | efe5ba51b2ad35116f5822a5eb611576be152104 | ac109d3848ff23f1dda6cdb2f5e5bdb335811967fc4fb60b5f7b9df5a301c5ba |

Copyright 2018 The Lexend Project Authors. Licensed under the SIL Open Font
License 1.1, with the reserved font name “RevReading Lexend”. The complete upstream
license is bundled alongside this file as `OFL.txt`, copied from
<https://raw.githubusercontent.com/googlefonts/lexend/main/OFL.txt>.
