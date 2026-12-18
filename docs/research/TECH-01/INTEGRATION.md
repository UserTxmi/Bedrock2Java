# Integration and decision

DOT 01 coordinates this research integration only after section A and separate integration authorization. Follow the three-worker cap. No merge to main or publication. Keep original reports, measured toolchains and per-PR evidence. Apply D108. No arbitrary time or memory threshold before a baseline exists.

1. Compare frozen base and three PR diffs. Reject cross-section changes, secrets, missing reviews or contract drift. Verify the connector recovery path. Run each section's tests against its own inputs before combining.
2. Use A's verified procedure on a clean host. Build converter.jar from B and emitter.jar from C. Use an empty directory for each run. Record checksums, versions, cache state and exact commit.
3. For each valid case, run the following from the integration workspace with absolute paths to the jars and fixture input. Resolve variables explicitly. The commands define the planned interfaces.

       java -jar "$CONVERTER" "$INPUT" "$OUT/payload"
       java -jar "$EMITTER" "$OUT/payload" "$OUT/project"
       cd "$OUT/project"
       ./gradlew --no-daemon clean build
       ./gradlew --offline --no-daemon clean build

   On Windows use gradlew.bat and PowerShell paths. Use offline mode with provisioned dependencies and a warmed wrapper. Verify a network-disabled replay separately where available. For a second clean run compare generated source and resources and report JAR hashes independently. Record cold/warm time and memory. Never substitute expected payloads in this step.
4. For missing, require exit 2 and TEXTURE-001. Stop before emission. Check an empty output path and preservation of preexisting files. Mutate a valid stack size to 5 outside the frozen inputs and verify the new value in the resulting mod.
5. Route Linux/Windows builds and graphics to approved runners where necessary. Report actual status for each OS, server startup, automated tests, authenticated client connection and manual play. Deliver only authorized files through a private candidate channel. Include hashes, source, reports and director guide.
6. PASS requires evidence for the specific criterion. FAIL is an observed unmet criterion. BLOCKED requires a named impediment. UNTESTED means no execution. Record narrower successes separately. Treat JDK, real builds, offline replay, reproducible sources and manual game acceptance as distinct outcomes. Keep gaps open until fixed or explicitly accepted by the director. Stop for the director's decision on E01.
