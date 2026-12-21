# Agent guide: NuvioPlusIPTV (Android TV fork)

For Claude Code, Codex and any other coding agent working in this fork. `CLAUDE.md` imports this file. This file belongs to the fork only: branches for pull requests to homelessbrian/NuvioPlusIPTV start from `upstream/dev` and leave it out.

## Features shared with the other forks

[tacodong/nuvio-fork-features](https://github.com/tacodong/nuvio-fork-features) holds the features this fork shares with the Desktop fork (`tacodong/NuvioPlusIPTV-Desktop`) and the Smart TV fork (`tacodong/NuvioPlusIPTV-SmartTV`): a spec, fixtures and tokens for each feature, pure Kotlin logic, and master strings. Read its `AGENTS.md` for how to work with it.

This fork does not compile the library yet. Until it does:

- Before changing one of these areas, read its spec in the shared repository and match its rules, or note where this fork differs:
  - **TiviMate-style guide** (`features/tivimate-guide/spec.md`): guide title marks (NEW, LIVE), Xtream base64 text, the 2-hour guide window and its rows. The spec lists where Android TV differs today: a lenient base64 decoder, and the half-hour floor taken from epoch time rather than the local clock.
  - **Multi-language** (`features/multi-language/spec.md`): the language list and code helpers, and the TMDB language settings. This fork stores `pt-br` where the others use `pt-BR`.
- `shared/nuvio-fork-features/FEATURES.md` (or the copy on GitHub) says what each fork has. When this fork gains or changes one of these features, update that file in the shared repository.
- To wire the library in, follow the "Android TV" section of each feature's spec: a git submodule at `shared/nuvio-fork-features`, one `srcDir` line in `app/build.gradle.kts`, and one-line calls marked `// Live TV (fork)`.
- If you build something here that the other forks could use, say so and offer to write it up in the shared repository.
