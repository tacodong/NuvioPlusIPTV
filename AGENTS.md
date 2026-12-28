# Agent guide: NuvioPlusIPTV (Android TV fork)

For Claude Code, Codex and any other coding agent working in this fork. `CLAUDE.md` imports this file. This file belongs to the fork only: branches for pull requests to homelessbrian/NuvioPlusIPTV start from `upstream/dev` and leave it out.

## Features shared with the other forks

[tacodong/nuvio-fork-features](https://github.com/tacodong/nuvio-fork-features) holds the features this fork shares with the Desktop fork (`tacodong/NuvioPlusIPTV-Desktop`) and the Smart TV fork (`tacodong/NuvioPlusIPTV-SmartTV`): a spec, fixtures and tokens for each feature, pure Kotlin logic, and master strings. Read its `AGENTS.md` for how to work with it.

`shared/nuvio-fork-features` is a git submodule of it, used by the unit tests only: the app's code is this fork's own, so any feature can still go to homelessbrian as an ordinary PR. After cloning, run `git submodule update --init shared/nuvio-fork-features`; compiling the unit tests stops with that hint if it is missing. Name the path: upstream's `libmpv-android` entry has no URL, so a bare `git submodule update --init` stops with an error.

- Before changing one of these areas, read its spec in the shared repository and match its rules:
  - **TiviMate-style guide** (`features/tivimate-guide/spec.md`): guide title marks (NEW, LIVE), Xtream base64 text, the 2-hour guide window and its rows.
  - **Multi-language** (`features/multi-language/spec.md`): the language list and code helpers, and the TMDB language settings.
  - **Voice search languages** (`features/voice-search-languages/spec.md`): the languages offered, saved picks, switching and the button's codes.
- `app/src/test/java/com/nuvio/tv/forkfeatures/SharedFixtureParityTest.kt` runs this fork's own code against the shared fixtures. Its known-differences lists say where Android TV differs today. A new difference fails the test: fix this fork's code, or add the case to the list with the reason. A fixed difference also fails it, until you take the case off the list. Run it with `./gradlew :app:testFullDebugUnitTest --tests 'nuvio.forkfeatures.*' --tests 'com.nuvio.tv.forkfeatures.*'`.
- Don't replace this fork's code with calls to the shared library: files that come from upstream keep their own code.
- `shared/nuvio-fork-features/FEATURES.md` says what each fork has. When this fork gains, changes or fixes one of these features, update that file and the fork's known differences in the shared repository. To take a newer shared version, run `git submodule update --remote shared/nuvio-fork-features` in this fork's own PR.
- If you build something here that the other forks could use, say so and offer to write it up in the shared repository.
