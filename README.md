# MC Script

An experimental, AI-independent **client-side** Fabric scene player targeting Minecraft Java **26.3**. It controls the local player using normal key mappings and view rotation, not teleportation or a fake player. This is an **experimental foundation**, not a finished release: the Minecraft integration has not yet been run in a live game.

## Install and build

Requires JDK 25, Minecraft 26.3, Fabric Loader 0.20.1+ and Fabric API for 26.3. Run `./gradlew build` (Windows: `gradlew.bat build`); the mod jar should be in `build/libs/`. Copy it and Fabric API to the game's `mods` folder. `./gradlew test` runs core tests; `./gradlew runClient` starts a development client. Network access to Gradle, Fabric and Mojang repositories is required.

Copy `examples/walk-and-look.mcs` to the game directory's `mcscript/` folder. In a world, use `/mcs list`, `/mcs load walk-and-look.mcs`, then `/mcs play`. Use `/mcs pause`, `/mcs resume`, `/mcs stop`, `/mcs status` or `/mcs screen` for a small status/stop screen. Opening any screen pauses playback; after closing it, explicitly resume. An overlay displays playback state. These are attended client commands; they are not server commands.

Playback obeys ordinary collisions, gravity and server rules; avoid hazardous terrain, and remain ready to stop. Movement holds a key for a bounded number of client ticks, not a guaranteed distance. The mod releases its synthetic key on pause, stop, completion, errors and world/player changes. It currently sets Minecraft's shared key state, so manually holding the same key at the same time can interfere; release and re-press it after playback. No arbitrary code, network requests, or command execution is available from scene files.

## Current scope and caveats

Implemented actions include `wait`, `move`, `look`, relative camera turns, local captions, hotbar selection, targeted block placement/mining and one-shot block/entity use. Parallel groups can combine nonconflicting resources, such as camera and movement; conflicts are rejected before playback. Interactions use the block or entity under the crosshair; server acceptance is not confirmed. Animal interactions follow normal Minecraft rules, not direct animal control. Hotbar selection does not move inventory items. There is no pathfinding, item-in-air action or in-game file selection yet. Camera interpolation is tick-based rather than frame interpolated. Earlier revisions built and passed core tests in GitHub Actions with Java 25. The current sandbox has no JDK, so verification of changes relies on CI. This implementation has **not** been tested in a live 26.3 client or on servers. Actual input timing therefore requires verification; do not treat this as production-ready.

See [format](docs/MCS_FORMAT.md), [actions](docs/ACTIONS.md), [architecture](docs/ARCHITECTURE.md), and [roadmap](docs/ROADMAP.md).
