# E01-A · section status

Only the draft [section/01-a → stage/01 (#10)](https://github.com/UserTxmi/Bedrock2Java/pull/10) is commissioned. No integration, product acceptance or release. All times below are UTC on 2026-12-19.

| Task | D108 | Reviewed local work | Evidence | Next action |
|---|---|---|---|---|
| A1 · command and orchestration | PASS | `47a646b`, follow-up `73666b3` | Five isolated checks; four required traces, Missing with zero backend calls, stable exits, cancellation and strict/permissive handling. | Retain the tests for the later authorized integration. |
| A2 · host | PASS (qualified Linux only) | `dc8dcf8cfe022f25d9f4189b68419e9b3e4c4485` | 31 host-specific tests passed, including a barrier-gated two-JVM race, bounded capture, sealed receipts and recovery. Windows-native check did not run. | Qualify a real Windows handle implementation separately; no fallback. |
| A3 · reports | PASS | `3087e578ea639c40616df6f0fcf10240ba0caf88` | Five report tests, independent five-case control and comparison across JSON, static Spanish HTML and log. Two earlier redaction failures fixed. | Keep privacy vectors and compare diagnostic field parity with any future real providers. |
| A4 · assembly | PASS (section controls) | `b0984537334e3e6fa6bb4bd498281e3867dcd976`, assembled `099d15478d204d95860f4ef9b03037d820516c89` | Application SPI; private installation outside the checkout, synthetic receipts, real launchers/exit codes on Linux, output preservation; two independent reviewers. | No integration action by this section. |

See [REPORT](REPORT.md), [individual evidence](CHECKS.tsv), [fingerprints](FINGERPRINTS.tsv) and [remaining limits](BLOCKERS.md). The reviewed-source and documentation heads have different trees; app and host object IDs in the report identify the actual code.

## R1 · issue #13 (2026-12-19 UTC)

R1 implementation and independent review completed within section A; use the current evidence rather than the historical initial figures above. See [R1: before/after, commands and reviews](R1.md), [individual D108 checks](CHECKS.tsv) and [fingerprints](FINGERPRINTS.tsv). No stage acceptance or integration.

## R2 · current section status

The R1 policy on optional editable properties is superseded. R2 checked the complete required four-entry policy, corrected the installed test doubles and made the Spanish CACHE-001 guidance mode-specific. **Section checks only:** normal 77 passed / 3 conditional skips; delivery 78 / 2; private installed controls 46/46 plus 11/11. The independent reviewer replayed the candidate. No shared files, host policy or sibling implementations changed. [Current report](R2.md) · [D108 by check](R2-CHECKS.tsv) · [fingerprints](R2-FINGERPRINTS.tsv). Stage acceptance is not commissioned.

## R3 · A3 operator guidance

The installed A application now gives actionable, non-causal PATH-001 guidance across all four available surfaces while keeping HOST-001 distinct. Independently rebuilt R3: 80 delivery tests passed; safe supplier fields survive all report projections and a deliberately divergent field is rejected. Section-only results with separate test doubles; see [R3 evidence](R3.md) and [D108 by criterion](R3-CHECKS.tsv).
