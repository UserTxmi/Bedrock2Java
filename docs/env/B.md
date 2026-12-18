# ENV-01-B · DOT 02

Follow [the shared protocol](ENV-01.md). Work on `research/env-01-b` from the director's exact base. Write only `docs/env/B.md`. Target `research/env-01` for the draft PR. Never merge.

Status IN_PROGRESS · 2026-12-18 UTC · Base `888a7ca5d3bddc158d686c53aa51ee5cc454389b`.

First evidence checkpoint from the DOT 02 managed cloud. The GitHub connector identified its authenticated actor as `UserTxmi`; the shell and connector are separate authentication contexts. Three technical roles were launched with `gpt-6.2-astra` and reasoning `max`. Findings still in progress are not asserted.

| Check | Capability | State | Sanitized evidence | Impact and alternative |
|---|---|---|---|---|
| ENV-01.01 | Distribution and version | UNTESTED | — | — |
| ENV-01.02 | CPU architecture | UNTESTED | — | — |
| ENV-01.03 | CPU availability and quota | UNTESTED | — | — |
| ENV-01.04 | RAM and container limits | UNTESTED | — | — |
| ENV-01.05 | Free workspace storage | UNTESTED | — | — |
| ENV-01.06 | JRE and JDK | UNTESTED | — | — |
| ENV-01.07 | Gradle or wrapper | UNTESTED | — | — |
| ENV-01.08 | Python | UNTESTED | — | — |
| ENV-01.09 | Git | PASS | 21:19:30–46 UTC: Git 2.56.1; HTTPS `ls-remote`, single-branch clone and detached worktree succeeded. | Public Git reads do not establish CLI write access. |
| ENV-01.10 | Authenticated repository read and base | PASS | Connector profile: `UserTxmi`; fetched base commit and all three briefs. `git ls-remote` put the B and integration refs at the full base above. | No token or account-setting changes; do not infer CLI authentication. |
| ENV-01.11 | Isolated branch push and remote verification | UNTESTED | — | — |
| ENV-01.12 | Maven Central metadata | UNTESTED | — | — |
| ENV-01.13 | Fabric Maven metadata | UNTESTED | — | — |
| ENV-01.14 | Minecraft dependency access | UNTESTED | — | — |
| ENV-01.15 | Scoped tool installation | UNTESTED | — | — |
| ENV-01.16 | Separate Git worktree | PASS | 21:19:46 UTC: `git worktree add --detach` at the base; distinct original and clean editable worktrees reported the same HEAD. | Isolate the writer; only the assigned report is staged. |
| ENV-01.17 | Concurrent delegation observed | UNTESTED | — | — |
| ENV-01.18 | Persistence across sessions | UNTESTED | — | — |
| ENV-01.19 | Local loopback server capability | UNTESTED | — | — |
| ENV-01.20 | Display and Xvfb | UNTESTED | — | — |

## Handoff

Remote write, independent recovery and PR capability will be recorded after they actually occur. The final handoff will include completed worker intervals and any limitations. Nothing here starts TECH-01.
