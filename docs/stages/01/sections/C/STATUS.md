# E01-C status · 2026-12-19 UTC

**Current R5 status:** ES-1 is corrected at the real C output port. With a new empty offline cache, Lima returns Spanish `CACHE-001`, `generated=true`, its 14 editable files and no mod. The independent R4 review found the D132 qualification unchanged. These tests do not claim a product build. [Public outcomes and D108](R5.md).

**Prior R4 status:** D134 identified a false rejection after a real offline Lima compilation on the preceding revision. The inspector now uses the single reviewed 26.3 interface fact. Synthetic inspectors and receipt-boundary tests prove the correction and its reversal; there is no corrected-revision product receipt yet. [R4 evidence and reviewer results](R4.md).

**Prior R3 status:** the installed Backend recognizes only the D132 catalog/layout/recipe attestation. It still checks its own host, pins and containment. Section verification and external-project preparation are not product builds. The five real products, a byte-identical external rebuild and the edited-stack build await a separately authorized capable host. [R3 evidence](R3.md).

**Historical R2 status:** BC-01/CA-01 and verified original-input preparation are tested. The offline control and product builds remain unexecuted on this host; E01-C is not accepted. See the [R2 evidence matrix and host runbook](R2.md).

## Historical R1 record

**Correction round R1 (2026-12-19):** see [R1 status at its checkpoint, D108 matrix and reproduction](R1.md). The real Backend now prepares its bundled, verified raw-input catalog on first connected use, with no seed property. An executable offline Loom image is **not** complete. The prior manual seed instructions below are historical and are not supported on this revision.

| R1 deliverable | Status | Handoff |
|---|---|---|
| C side of #14 | Verified | Invalid formatting yields PLAN-001 and generated=false before workspace access; valid Unicode remains exact. |
| #15 initial resolver | Verified for the fixed, partial catalog | 213 entries fetched from empty in the real no-argument provider, then all rehashed in warm and offline modes. |
| #15 executable image and production JAR | Blocked | Missing reviewed recursive closure/Gradle-Loom offline projection; namespace prerequisite unchanged. No mod or receipt. |
| Independent R3/R4 and section delivery | Verified at code checkpoint | 85 normal and 86 delivery tests passed; see R1 report for conditional skips, timestamps and checksums. |

## Archived initial E01-C record (prior head `534704a2ac10a1cc4b67d6fb08a09406767621c3`)


Base `047789f07fec1e801d27ca622004c34acd553138`. Code checkpoint [e2abf618dc13](https://github.com/UserTxmi/Bedrock2Java/commit/e2abf618dc1334f67ff0a848f8cc5f71e8fcea5b); tested code tree `f0a1e9fe154b91cbcc350234d9a4d3878169468c`. The draft PR head adds only section records. This section is not accepted; there is no production build receipt on this host.

| Task | State | Code | Evidence | Next action | UTC |
|---|---|---|---|---|---|
| E01-C1 | COMPLETED within C | checkpoint above · fabric/ | Validated plans, original icons, deterministic 14-file projects, cross-check by a non-author | Keep original vector assertions on subsequent changes | 03:06–03:09 |
| E01-C2 | BLOCKED in real build | checkpoint · adapter/ | Process cancellation, bounded output, approved-seed validation and cache-miss tests pass; actual independent control stopped at host namespace preflight | See C-HOST and C-SEED | 03:05:55 |
| E01-C3 | COMPLETED for scoped inspector controls | checkpoint · inspection/ | 32 JAR + 9 inventory controls; actual new Loom-produced JAR not available | Recheck compatibility against real production output on a compatible host | 03:05–03:09 |
| E01-C4 | BLOCKED in end-to-end positive criteria | checkpoint · FabricBackend | Service-loaded Backend, invalid-plan-first, clean generation and negative receipts tested. Five genuine invocations returned HOST-001 before Loom | Run isolated positive builds and re-inspect, not a substitute compiler | 03:07:10–03:09:09 |

See [REPORT](REPORT.md) for commands, independent review and hashes; [BLOCKERS](BLOCKERS.md) for precise recovery conditions. No stage integration, acceptance, CI or handoff of a binary is implied.
