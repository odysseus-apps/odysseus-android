# Third-party notices

Odysseus is licensed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)).
Everything below is distributed with it under a license that is compatible with GPL-3.0
(permissive licenses and Apache-2.0 may be combined into a GPL-3.0 work; CC BY 4.0 data may be redistributed with attribution).
The complete corresponding source is this repository.

## Libraries (compiled into the app)

| Component | License |
|---|---|
| Kotlin, kotlinx.coroutines, kotlinx.serialization (JetBrains) | Apache-2.0 |
| AndroidX: Core, AppCompat, Activity, Lifecycle, Navigation, Room, DataStore, SQLite, Compose (UI, Foundation, Material 3) | Apache-2.0 |
| Hilt and Dagger (Google) | Apache-2.0 |
| Tink for Android (Google) | Apache-2.0 |
| LiteRT (Google AI Edge) | Apache-2.0 |
| SQLCipher for Android (Zetetic) | SQLCipher Community Edition license (BSD-style); includes SQLite, public domain |

Apache-2.0 text: <https://www.apache.org/licenses/LICENSE-2.0>. Test-only tools (JUnit, Robolectric, Compose test) are not shipped.

## Fonts

| Font | License |
|---|---|
| Inter, Copyright 2020 The Inter Project Authors | SIL Open Font License 1.1 ([docs/licenses/Inter-OFL.txt](docs/licenses/Inter-OFL.txt)) |
| IBM Plex Sans Arabic, Copyright 2017 IBM Corp. | SIL Open Font License 1.1 ([docs/licenses/IBMPlexSansArabic-OFL.txt](docs/licenses/IBMPlexSansArabic-OFL.txt)) |

## Image model

`nsfw_mobilenet_v2_224.tflite` is converted by `tools/convert_model.py` from the
[nsfw_model](https://github.com/GantMan/nsfw_model) release 1.1.0 (MobileNetV2), Copyright (c) 2020 The nsfw_model Developers, MIT License.
The file is generated at build time and is bundled in release APKs.

## Data

| Data | Source | License |
|---|---|---|
| Adult, gambling and social-media site lists (`app/src/main/assets/sites`) | [StevenBlack/hosts](https://github.com/StevenBlack/hosts), Copyright (c) 2026 Steven Black, plus a few official domains added by this project | MIT |
| English and Arabic word lists (`app/src/main/assets/lists`) | [LDNOOBW](https://github.com/LDNOOBW/List-of-Dirty-Naughty-Obscene-and-Otherwise-Bad-Words), filtered to sexual terms and extended by hand | CC BY 4.0 ([text](https://creativecommons.org/licenses/by/4.0/)) |
| Franco-Arab word list | Written for this project | GPL-3.0 |
| Built-in quotes (`app/src/main/assets/quotes`) | Quran and hadith texts; short quotations from Dr. Emad Rashad Othman's public YouTube series "Understanding Recovery" (فهم التعافي) and its comments, credited only as a comment on one of his videos | Quotations, credited to their authors. If you are the author of a quotation and want it removed, open an issue |

Changes to the CC BY 4.0 lists: sexual terms only (insults, slurs and words with everyday meanings were removed), merged with the project's own lists.
`tools/fetch_lists.sh` and `tools/build_lists.py` rebuild the lists from their sources.

## MIT license (site lists and image model)

```
Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
documentation files (the "Software"), to deal in the Software without restriction, including without limitation
the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and
to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions
of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED
TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL
THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF
CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
IN THE SOFTWARE.
```

Copyright holders for the MIT-licensed parts: Steven Black (site lists) and The nsfw_model Developers (image model).
