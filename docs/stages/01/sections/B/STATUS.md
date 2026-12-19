# E01-B status · section only

**E01-B R3 / ES-1:** [Spanish public findings, exact outcomes and independent review](R3.md). The B correction is verified for section review; draft #11 and tracking issue #14 remain open. See the [104 production decisions](R3-INVENTORY.tsv) and [104 before/after regression cases](R3-CHECKS.tsv).

**E01-B R2 / issue #14:** [BC-01 correction and evidence](R2.md); BA-01/02 and AB-01 verified. Draft section handoff only. The table-only R1 policy below is historical.

**R1 / issue #14:** See [correction, tests and independent review](R1.md). The draft PR remains the section handoff, not stage or director acceptance.

Branch `section/01-b` targets `stage/01`. The authorized base is `047789f07fec1e801d27ca622004c34acd553138`. No shared edits; no stage integration, director acceptance, binary distribution or game run.

| Task | State | Task worktree commit (local evidence) | Repro / UTC, 2026-12-19 |
|---|---|---|---|
| E01-B1 | COMPLETED in section | `cc3367559322e49ea78ca27b4b851636fc7ad0b5` | Reader, manifests, JSON, typed source; 33 JUnit cases. 02:59–03:01:49Z. |
| E01-B2 | COMPLETED in section | `33e4b7052a314c085722dd81c95299ab924ae55e` | Planner/typed IR and losses; 20 JUnit cases. 02:59:38–03:03:33Z. |
| E01-B3 | COMPLETED in section | `2c8fae32d6a2c637e4ec5b40462d694879f51283` | Atlas/PNG; 18 JUnit cases. 02:59:27–03:02:53Z. |
| E01-B4 | VERIFIED in section, bounded to the stated API | Tested software tree `9cbfffc9171a03c457d782056cb1e856bf418696` | Service assembly, Snapshot rechecks and 23 own JUnit cases; independent R3 plus strengthened test-harness review. Started 03:03:24Z after B1/B2/B3 evidence. See REPORT and BLOCKERS before reuse. |

Local task tips identify the worktrees used for measurement. The PR head and remotely retrievable tree identify the consolidated delivery. Only the section was assembled; acceptance is not being asserted.
