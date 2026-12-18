# ENV-01 · Cloud environment assessment

Status pending. Each DOT runs the same checks on its own cloud environment. Use the assigned A, B or C brief. Keep the same director-provided base SHA. Do not change protections, CI, main, shared files or other DOT branches. No implementation work.

## Protocol

1. Ask a worker to verify repository, actor and base SHA without printing credentials. Create the assigned research branch. Reuse verified work on resume. If the base is missing, finish environment-only checks and report the precise blocker.
2. Delegate up to three concurrent roles. One writer owns Git, worktrees and the final report. Two read-only workers assess resources and toolchains, and network and runtime capabilities. Have them return a short non-secret role marker and start/end timestamps to check overlap. A configured cap alone proves nothing about actual overlap.
3. Use PASS, FAIL, BLOCKED or UNTESTED per check. Record short sanitized commands, observations, UTC time, impact and fallback. Avoid system-wide installation or credentials in output. Prefer isolated disposable paths and bounded probes. A reachable site does not prove dependency resolution.
4. The writer updates only its assigned report and selectively stages it. Inspect the diff before pushing the branch. Compare local HEAD to git ls-remote for that branch, then fetch it into an isolated checkout and confirm the report. Record the verified SHA in the handoff so the report need not contain its own commit hash. If denied, retain the report locally and return it privately.
5. When explicitly authorized, open a draft PR only against the assigned integration branch. Record actual actor, base, head and PR URL or exact reason skipped. No merge. A successful push does not prove PR rights.
6. Report progress in Spanish, including evidence, missing capabilities and safe alternatives. Recheck persistence from a subsequent session using a harmless token in a private scratch directory and compare against remote recovery. Leave persistence UNTESTED until observed.

## Probe guidance

Read distribution from /etc/os-release. Compare CPU and memory with available container quotas. Check workspace capacity, java and javac independently, available Gradle or wrapper, Python and Git. Use a disposable local repository for worktree operations if necessary. Test isolated installation with a local harmless tool in a temporary prefix. For network checks use allowed HTTPS requests to known public Maven Central, Fabric Maven and Mojang version metadata URLs. Where possible download one small public metadata item and validate its format. Defer actual target downloads and compilation to TECH-01 if no target is pinned. Probe only loopback binding on an ephemeral port, then close it. Distinguish this from a Minecraft server test. Check for Xvfb and a display separately from a working game client.

## Comparison

The director or assigned integrator compares all three reports. Map every gap to cloud, CI, local acceptance or unresolved. Missing optional capabilities can be routed elsewhere. Require demonstrated independent Git round trips or an approved recovery route before relying on parallel pushes. Record a recommendation for TECH-01 without starting it.
