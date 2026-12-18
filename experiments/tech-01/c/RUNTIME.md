# TECH-12 · runtime verification and handoff (C3/C5)

**Boundary.** Each run uses one synthetic case, a fresh private game profile/world, and the exact
26.3 release, Loader 0.20.1, API 0.169.0+26.3 and full JDK 25. Both cases have mod ID
`b2j_probe`; never put both JARs in one profile. Record UTC time, OS, commit and production
JAR SHA-256 before a run. Do not publish game libraries, client assets, worlds or account data.

## Which checks actually ran?

The historical run and its results are recorded in [C5](evidence/C5.md). The registry unit
probe ran against JARs built by the **alternative** Gradle Java harness, not Loom. It did not
start a game. Under D108, server GameTest, client GameTest, singleplayer and dedicated server
startup are each **UNTESTED**: no corresponding command was invoked. Server runs require a
suitable private environment with licensing resolved by the responsible owner. Client GameTest
requires a working graphics surface; singleplayer additionally needs an entitled profile.
The attempted display preflight below has its own FAIL/BLOCKED results. The game commands in
this runbook are **future** controls; R1 neither authorizes nor runs them. The generated
project's `report.json` records only `GENERATED`; never upgrade it from external harness results.

## Evidence ladder (one D108 decision per observation)

1. **GENERATED:** inspect editable Java, mod metadata, item definition, model, translation and
   unchanged input PNG. A Java source file that calls a register method does not prove registration.
2. **COMPILED:** record the compiler/build path, production JAR contents, class hashes and exact
   target dependencies. Report direct javac packaging separately from the Loom wrapper build.
3. **REGISTRY UNIT:** in an isolated JVM, load the actual production mod via the Fabric Loader
   JUnit launcher, bootstrap the genuine Minecraft registry, assert the ID was absent, invoke its
   discovered common entrypoint, demand a lookup of exactly that ID and observe the maximum stack
   on a real item stack, then split a stack of maximum + 1 and check both resulting counts. Do not start the game or a listening server. This is not a GameTest,
   save/load, rendered model, connection or multiplayer result.
4. **GAMETEST (server/client separate):** on an approved runner, apply Fabric's separate
   `gametest` source set and dedicated test-mod metadata to a disposable copy, **not** the
   production common entrypoint. A server-side `fabric-gametest` test must look up the exact ID
   and assert stack count/splitting in a world; fail on the default/air entry. A
   `fabric-client-gametest` test uses an isolated world and waits for rendering; check the
   translated name and appearance against the fixture and preserve a screenshot keyed by JAR hash.
   Do not treat a successful launch or a screenshot alone as a passing assertion. The configured
   server GameTest may run as part of `build`; keep it disconnected from ordinary packaging here.
   After all prerequisites are met, enumerate tasks with `./gradlew tasks --all` and use the
   configured `runGameTest` and `runClientGameTest` tasks. No acceptance option is set by
   this project. See [Fabric's testing guide](https://docs.fabricmc.net/develop/automatic-testing).
5. **SINGLEPLAYER:** use a separately entitled account and a known-good graphical profile.
   With US English, creative/commands enabled and empty inventory, run
   `/give @s b2j_test:ruby 17` or (in the other profile) `/give @s b2j_test:azure 9`.
   Verify *Test Ruby*, a red diamond and stacks of 16+1; *Test Azure*, a blue diamond and
   stacks of 8+1. Quit and reopen the same world, observe the same inventory. Record rendering,
   counts and save/reopen individually; acceptance belongs to the director.
6. **DEDICATED / MULTIPLAYER:** only the responsible owner can authorize an already
   license-cleared test environment. Never create EULA acceptance or change permissions for them.
   Keep networking private (bind loopback only, no public host, port forward or tunnel).
   Use identical hashes on the dedicated server and entitled client. Record: process starts and
   finishes loading; authenticated client joins; give/split commands produce the expected result;
   disconnect and reconnect without restarting; stop gracefully and reopen the same data; reconnect
   and verify counts. If a second authorized client is available, test an item transfer and verify
   both inventories. Keep each result separate. One successful connection cannot stand for two clients.

## Cloud display preflight · 2026-12-18, 21:50–21:51 UTC

| Criterion | D108 | Evidence |
|---|---|---|
| A display was already usable by shell tools | FAIL | DISPLAY/WAYLAND_DISPLAY unset; xdpyinfo could not open a display. No /dev/dri. |
| Retrieve isolated Xvfb | PASS | Verified Debian trixie InRelease signatures using the existing Debian keyring, then Packages.xz SHA-256 and package SHA-256 before extracting under private scratch. Xvfb 2:21.1.16-1.3+deb13u4, SHA-256 893d87bf159b6de077a929fc796a73c39f837d45310b2076e3eeebebb80552b6. No global install. |
| Software Vulkan device enumeration without display | PASS | Privately extracted mesa-vulkan-drivers 25.0.7-2+deb13u1 and vulkan-tools 1.4.304.0+dfsg1-1; vulkaninfo listed llvmpipe LLVM 19.1.7 CPU, Vulkan 1.4.305. It explicitly skipped surface information. |
| Establish a private X11 surface | BLOCKED | Xvfb with TCP disabled could not establish local sockets; xdpyinfo had no display. No relaxation of host policy. No surface or usable game graphics verified. |

On an authorized graphics runner, require both `xdpyinfo` and a working Vulkan surface/device
(or a known-good native desktop), not just Vulkan enumeration. Record test type, loader game log,
resource-load errors and, for visual acceptance, the actual screen. No personal computer, CI
workflow changes or game-account login used during this research. A logged-in client and licensed
server must be supplied independently by the responsible owner for later acceptance.

## Non-server registration check

`runtime/fetch-test-deps.py ABSENT_DIRECTORY` fetches the pinned [Fabric launcher metadata](https://meta.fabricmc.net/v2/versions/loader/26.3/0.20.1),
verifies its SHA-256, then verifies every required helper JAR. Fabric Loader JUnit 0.20.1
(Apache-2.0) and JUnit Platform console standalone 1.10.0 (EPL-2.0) are test-only. They are
not shipped in the mod. No game code is copied into this repository.

    export JAVA_HOME=/absolute/path/to/verified/jdk-25
    python3 runtime/fetch-test-deps.py "$PRIVATE/new-test-deps"
    bash runtime/registry-check.sh "$PAYLOAD" "$PRODUCTION_MOD" "$CLASSPATH_FILE" \
        "$PRIVATE/new-test-deps" "$PRIVATE/new-unit-work"

Supply the absolute Linux classpath of C1's verified artifacts, including the game JAR, Loader,
Fabric API and non-native libraries. These commands use the generated **mod JAR**; the harness
does not generate a replacement item, weaken frozen registries, install a generated project into
an existing game, or call a Minecraft client/server main method. A failing code/exit, missing
artifact, unsupported registry phase or skipped test is not a pass.

## Scope of P01

**ADAPT** the [official Fabric unit/GameTest split](https://docs.fabricmc.net/develop/automatic-testing)
and separate test source sets; no licensed sample code copied. The JUnit listener in the
[0.20.1 Loader source](https://github.com/FabricMC/fabric-loader/blob/0.20.1/junit/src/main/java/net/fabricmc/loader/impl/junit/FabricLoaderLauncherSessionListener.java)
sets up the loader/test classloader without launching Minecraft main. Fabric's published
GameTest example explicitly ties an option to EULA acceptance; that example is **not** copied.
The pinned [legacy generator](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/generator.py)
can inform naming/layout but does not supply runtime evidence for these two emitted mods.
Retest on a version change or a runner with a usable display and separately resolved license.
