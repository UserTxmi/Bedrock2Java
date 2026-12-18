# Plain-Java control (alternative; not Fabric Loom)

On a host where the stock Loom plugin cannot configure, this probe independently answers:
can the generated sources compile against the real target APIs, and what do the resulting
packaged classes and resources contain? It uses the official Gradle Java plugin with
`javac --release 25 -proc:none`. Unlike Loom, it neither prepares mapped game artifacts
nor runs Fabric's specialized tasks. Modern Minecraft 26.3 exposes named classes directly.
Nothing from the compile-only classpath is bundled. This is NOT evidence that the intact
Loom project built or that a game, server, or client ran.

1. Use the private pinned JDK and Gradle setup described in `../../control/README.md`.
2. With Python 3.11 or newer, run `python3 ../prepare-classpath.py "$NEW_PRIVATE_CACHE"` on Linux. Only public
   version-pinned artifacts are downloaded. Mojang files use the upstream size/SHA-1
   recorded in locally SHA-256-pinned version metadata; Fabric jars use published SHA-256.
   `observed-sha256.txt` records what was fetched. Do not share the cache or its jars.
3. For each generated project independently, copy this harness into a new private directory.
   Do not point Gradle at the checked-in harness or share output directories between cases:

       cp -R /absolute/section/c/tools/plain-java "$NEW_HARNESS"
       "$PROJECT/gradlew" -p "$NEW_HARNESS" --no-daemon --offline --console=plain \
         -PverifiedCache="$PRIVATE_CACHE" -PgeneratedProject="$PROJECT" clean build

   The wrapper distribution must already be provisioned. `--offline` here means Gradle
   offline mode, not network isolation. `build/libs/b2j_probe-0.0.1.jar` is the diagnostic
   result. Compare against the golden properties and check jar contents separately.
