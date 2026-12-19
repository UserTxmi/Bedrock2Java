# E02-C status · 2026-12-19 UTC

Draft [#19](https://github.com/UserTxmi/Bedrock2Java/pull/19), `section/02-c` → `stage/02`. No integration or acceptance. Frozen base `e00c435e4c8c9ac47fd0d2ef1002af607599a1b4`. The original section's checked provider and tests are in published commit `51ef086c955fa7c8cfbea414f9aa47b7eed3488a`. Its successor `868bfa31cc993772144c3a8fd3440241a3b9eb35` is the R1 starting head. See R1 below for the expanded tests; the producer remains byte-identical.

| Task | D108 | Observable result | UTC |
|---|---|---|---|
| C1 · validate / resolve | PASS | Invalid transport refused; five declared resolutions; 96 independent mixed graphs. | 21:32:29–21:40:02 |
| C2 · diagnostics / counts | PASS | Ordered Spanish causes, actions, pointers, candidate evidence and disjoint groups. Counts distinguish files from observations. | 21:32:46–21:39:13 |
| C3 · reports | PASS | Round-trip structured report, visible Spanish log and exactly escaped static HTML; byte bounds and interruption. | 21:32:59–21:39:13 |
| C4 · real Reporter | PASS | One installed provider; offline delivery 39/39 and forced replay 39/39 including one shared contract check. Additional socket-denied replay 8/8. | 21:38:13–21:40:33 |
| A/B, installation and operator publication | UNTESTED | Out of section; no sibling code, file publication or conversion exercised. | — |

See [REPORT](REPORT.md) and [BLOCKERS](BLOCKERS.md) for commands, receipts, non-author reviews and the limits of this result.

## Verification R1 · tracking [#22](https://github.com/UserTxmi/Bedrock2Java/issues/22)

* **I-CA — FAIL before, PASS after.** The old oracle accepted SOLO missing one declaration while its issue and JSON remained correct. The strengthened test requires a distinct declaration record and its own candidate witnesses; the real Reporter had emitted the correct row. No production defect was demonstrated.
* **I-BC — PASS.** Real Reporter: 64/65 path components, 57/58-letter wrapper stems, and 160/161 Unicode scalars in four fields. Only the out-of-limit inputs threw `LIMIT-001` without a Bundle. No codes or limits changed. This is C-side evidence for the contrast with [#23](https://github.com/UserTxmi/Bedrock2Java/issues/23), not a B result.
* **Delivery — PASS.** Repeated frozen baseline: 7 pass / 1 skipped. The section-head `inspectBase` ran 49 pass / 4 skipped; the forced offline delivery ran 54/54. After Gradle exited, 31/31 targeted tests and 53/53 in a separate reinforced review passed with socket creation denied. The 96 graph cases are inputs within one JUnit test, not 96 extra tests.
* **Not claimed.** No CLI, A/B crossing, installation, real add-on, integration or acceptance. See the [R1 evidence and commands](REPORT.md#r1--declaration-witnesses-and-input-boundaries), including individual before/after verdicts.
