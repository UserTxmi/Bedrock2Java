# E02-A · Blockers and boundaries

| ID | Status | Impact and evidence | Owner / condition to reopen |
|---|---|---|---|
| A-HOST-WINDOWS | BLOCKED | The selected cloud host is Linux x64; no native Windows host was available for qualification. Native Windows test is conditional, not a pass. A simulated unsupported ABI and denied native access both failed closed. | A and direction: separate authorized native evidence with equivalent safe primitives. |
| A-HOST-BTRFS | BLOCKED | No Btrfs mount in the test deployment. Only ext-family and tmpfs are allowlisted; actual inputs in these tests were on tmpfs. No filesystem fallback was introduced. | A and direction: qualify the complete capture/publication chain independently before changing policy. |
| A-SIBLINGS | UNTESTED | The real Reader, Reporter, complete inventory/graph semantics, real add-ons and end-user acceptance were not exercised together. Frozen data and test-only ports are not sibling implementations. | Future explicit integration assignment; this section does not own it. |
| A-E01-PRODUCT | UNTESTED | E01 section tests ran, but not a new product conversion, mod compilation, server or game. | Separate authority; do not repeat prior campaigns. |

No unresolved shared-contract discrepancy or required Linux section task remains. The additional noncooperative-provider and same-account threat limits are in REPORT.md; do not treat a successful synthetic corpus as a general certification.
