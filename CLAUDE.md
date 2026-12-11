# CLAUDE.md

This file provides guidance for AI coding agents working in this repository (`AGENTS.md` symlinks here).

## Project overview

SkyBlock Enhancements is a Fabric client mod for Minecraft (Hypixel SkyBlock) providing focused, polished quality-of-life features. Written in Java, built with Gradle + Loom + Stonecutter.

**Branch `2.0` is a from-scratch rebuild for Minecraft `26.3`** with a curated 12-feature set and unified shared infrastructure. See [REBUILD_SPEC.md](REBUILD_SPEC.md) for the exact feature scope, shared infrastructure plan, and removed legacy systems. The 1.x implementation remains on `main` for reference only — do not blindly copy legacy patterns into `2.0`.

## Build system

This repo uses **Stonecutter** (`dev.kikugie.stonecutter` 0.10.1) + **loom-back-compat** (0.4.3) targeting Minecraft `26.3` (Fabric-only).

- Edit source **only** in `src/main/java` and `src/main/resources` — **never edit anything under `versions/`** (generated per-version working copies managed by Stonecutter).
- Centralized properties (mod metadata, Fabric Loader, Fabric API, MidnightLib, HM API, ModMenu, RPC versions) live in `stonecutter.properties.toml`.
- `loomx.loom_version=1.19-SNAPSHOT` lives in `gradle.properties` (`loom-back-compat` 0.4.3 reads it as a Gradle property, not from TOML).
- `deps.rpc_version` is pinned by Modrinth version **ID** (`IM1rEA8n`) to avoid resolving the wrong MC version's `1.3.0-fabric` artifact.
- `fabric.mod.json` and `skyblock_enhancements.mixins.json` are templated via `processResources` (`${id}`, `${version}`, `${minecraft}`, `${java}`, etc.) — do not hand-edit resolved values.
- Java 25 (Adoptium) is required for both the mod toolchain and the Gradle daemon (`gradle/gradle-daemon-jvm.properties`).

### Common commands

Run all Gradle commands through the wrapper (`./gradlew`):

```bash
./gradlew build                 # compile, processResources, tests, and package jar
./gradlew :26.3:build           # build the 26.3 node explicitly
./gradlew :26.3:buildAndCollect # build and copy jars into build/libs/<mod.version>/
./gradlew :26.3:runClient       # launch the dev client (shared run/ directory)
./gradlew test                  # run JUnit 5 tests
./gradlew publishToAllPlatforms # publish to Modrinth/CurseForge (dry-run without tokens)
```

## Architecture

Package root: `com.github.kd_gaming1.skyblockenhancements`.

- **`SkyblockEnhancements`** — `ClientModInitializer` entry point. Initializes `MidnightConfig`, registers shared infrastructure, and wires up feature modules.
- **`config/`** — `SkyblockEnhancementsConfig` (MidnightLib), exposed via `/sbe` / `/skyblockenhancements` and ModMenu.
- **`command/`** — Fabric client commands (`Commands`).
- **`feature/`** — One subpackage per feature (see [REBUILD_SPEC.md](REBUILD_SPEC.md)).
- **`mixin/`** — Mixins registered in `src/main/resources/skyblock_enhancements.mixins.json`.
- **`util/` & `io/`** — Shared infrastructure (Hypixel location state, unified SkyBlock item/lore inspector, atomic JSON I/O, `GuiContext`, color/text & HUD feedback helpers).

### Conventions

- All user-facing text goes in `src/main/resources/assets/skyblock_enhancements/lang/en_us.json` (literal `%` written as `%%`), not hardcoded English `Component.literal(...)`.
- Embedded dependencies: `MidnightLib` and `hm-api` (`net.azureaaron:hm-api`) are bundled via `include(...)`.
- When asked to create a git commit, always include a `Co-Authored-By` trailer (e.g. `Co-Authored-By: Antigravity <noreply@google.com>`).

## graphify

This project has a knowledge graph at `graphify-out/` with god nodes, community structure, and cross-file relationships.

Rules:
- For codebase questions, first run `graphify query "<question>"` when `graphify-out/graph.json` exists. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts.
- If `graphify-out/wiki/index.md` exists, use it for broad navigation instead of raw source browsing.
- Read `graphify-out/GRAPH_REPORT.md` only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).

# Development Workflow

## Documentation

- `CLAUDE.md` / `AGENTS.md`: Project architecture, build setup, and workflow guidance.
- `REBUILD_SPEC.md`: Feature list, **live rebuild progress**, already-built shared infrastructure table, and verified MC `26.3` API notes. Always read this at the start of a feature chat and mark the feature (and any new shared infrastructure) `Done` when finished.
- `IMPLEMENTATION_LOG.md`: Record of implementation decisions and reasoning. Keep entries concise (maximum 500 lines total).

## Workflow

### 1. Investigate First

Before writing any code, investigate the requested feature or reported issue.

- If any requirement is unclear, **stop and ask for clarification** before proceeding. Do not make assumptions.
- Explain your findings briefly after the investigation.
- If the investigation naturally splits into independent tasks, suggest running parallel sub-agents when it provides a meaningful speed or quality improvement.

### 2. Present a Plan

After completing the investigation:

- Present a short implementation plan or specification.
- Explain how you intend to solve the problem.
- Wait for explicit approval before writing any code.

### 3. Implement

Once approval has been given:

- Implement the planned changes within the approved scope.
- Avoid unrelated refactoring unless required to complete the task safely.

### 4. Validate

Before considering the work complete:

- Run all relevant tests and `./gradlew build` to ensure the project builds cleanly.
- If manual in-game testing is required, describe what to test, how to reproduce it, and the expected result, then wait for the user to report back before finalizing.

### 5. Documentation

After all testing has passed:

- Add a concise entry to `IMPLEMENTATION_LOG.md` describing what changed, why, and any notable decisions.
- Run `graphify update .` to keep the project graph current.
- If the work fixes a bug or introduces a user-visible feature, update `CHANGELOG.md` with a short, non-technical end-user description.
