# Technical debt

P0 blocks integration or acceptance. Resolve P1 before the affected system. Schedule P2 improvements and track P3 optimization opportunities.

| ID | Priority | Cause and impact | Modules | Owner | Resolution condition | State |
|---|---|---|---|---|---|---|

| E01-HOST | P0 | Standard Windows provider lacks SecureDirectoryStream. Containment and no-clobber publication require independent review on both OSes. | host | A | Prove safe native operation or report HOST-001 before reading; no Windows support claim until proven. | OPEN |
| E01-LOOM | P0 | Restricted hosts can block isolated Gradle/Loom. | build-adapter | C | Demonstrate isolated build and inspected production mod, never fall back silently. | OPEN |
