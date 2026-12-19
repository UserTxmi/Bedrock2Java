# Technical debt

P0 blocks integration or acceptance. Resolve P1 before the affected system. Schedule P2 improvements and track P3 optimization opportunities.

| ID | Priority | Cause and impact | Modules | Owner | Resolution condition | State |
|---|---|---|---|---|---|---|
| E01-HOST | P0 | Standard Windows provider lacks SecureDirectoryStream. Containment and no-clobber publication require independent review on both OSes. | host | A | Prove safe native operation or report HOST-001 before reading; no Windows support claim until proven. | OPEN for Windows; D145 limited to tested Linux tmpfs. Native guard untested. |
| E01-LOOM | P0 | Restricted hosts can block isolated Gradle/Loom. | build-adapter | C | Demonstrate isolated build and inspected production mod, never fall back silently. | RESOLVED for tested Linux (D140/D144); requalify on host changes. |
| E01-STORE | P1 | Direct use of Btrfs as an application root is not qualified. | host | A | Prove containment and atomic publication before adding another filesystem. | OPEN |
| E01-SIZE | P1 | Bytes.data() clones before consumers can check its size; the host must bound data before capture. | contracts | Integration | Retain producer bounds. Review explicit size access before expanding inputs; do not change frozen e01/v1. | OPEN |
| E01-TRANSFER | P2 | D142 interrupted transfer; no demonstrated cause or automatic recovery. | build-adapter | C | Preserve integrity checks and investigate on recurrence; do not infer recovery from a fresh success. | OPEN |
