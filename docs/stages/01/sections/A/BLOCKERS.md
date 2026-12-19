# E01-A · qualification limits and resolved findings

| ID | D108 | Impact / evidence | Disposition and unblock condition |
|---|---|---|---|
| WIN-Q | BLOCKED | No authorized native Windows worker or qualified Windows containment adapter. | Keep HOST-001 before operator path access. Need authorized native Windows, handle-anchored reparse/identity and no-replace proofs before enabling this platform. |
| WIN-RUN | UNTESTED | Native Windows guard, PowerShell launcher, NTFS permissions/reparse/cross-process atomicity, native Windows install. Linux policy simulation and source review are not a Windows execution. | A Windows owner can execute the preregistered guard on an approved machine. Do not weaken it or change personal profiles. |
| PORTS | UNTESTED | Production B/C discovery in a combined product, Minecraft/Fabric build or runtime, manual execution and game/server acceptance. | Outside this section. Only the director may authorize integration or game testing; test doubles are not game evidence. |
| HOSTS | UNTESTED | Network stores, other kernel ABIs, filesystems not positively identified, other OSes; platform-wide advisory clearance, signing and quotas. | Runtime probes fail closed. Qualify additional configurations separately. Local metadata integrity is not signer trust. |
| CRASH | UNTESTED | Power-loss durability, abrupt kernel/VM loss and reboot were not exercised. | Same-filesystem atomic no-replace, interruption, retry and preserved outputs were tested, not fsync/crash durability. No automated deletion of old private remnants. |
| PRIV-1 | FAIL (historical, fixed) | Two synthetic privacy probes initially found unfiltered labelled path/credential-shaped fields. No private data or actual credentials were used. | Final patch `3087e57`: both reproduced controls PASS in an independent run. |
| R4-REVIEW | PASS | Reinforced checks added for bounded ZIP iteration, local/central-directory agreement, compiled-class/source correspondence, semantic model/icon links, wrapper properties and final receipt seal. | Rerun the section tests when layout, ZIP metadata, resource schema, filesystem, toolchain or trust assumptions change. |

No outstanding blocker for a **draft section PR**. The rows above preclude unqualified platform, product, or stage acceptance claims.

## R1 · issue #13 (2026-12-19 UTC)

R1 removes the typed-trace, editable-receipt, Linux-reserved-spelling and phase-diagnostic blockers under the tested profile. Native Btrfs and Windows are still not qualified. The issue remains open for its owner. See [R1: before/after, commands and reviews](R1.md), [individual D108 checks](CHECKS.tsv) and [fingerprints](FINGERPRINTS.tsv). No stage acceptance or integration.

**Synthetic hash comparability:** cross-timezone output byte identity FAILS. The private install is unchanged; pin TZ=UTC to compare this test JAR and its digest-bearing reports. Receipt verification still covers the actual bytes. See the two-zone control in [R1](R1.md).

## R2 · current limits

On the predecessor, the completeness defect is confirmed statically; runtime reproduction of five modified, otherwise-valid older receipts is **UNTESTED**, not a measured before-pass. On the corrected candidate, all five incomplete **new synthetic** projects were refused and every prior output byte was preserved. Neither an offline flag nor omission of it proves physical network state. Windows and Btrfs qualification remains **BLOCKED** and native tests **UNTESTED**; integration, real sibling providers, the game and manual acceptance are **UNTESTED**. There is no open R3/R4 finding about the corrected cloud-Linux section. Issue #13 remains open. [Evidence and next action](R2.md).

## R3 · disposition

Resolved in A: a correct early capture rejection previously offered only a host-capability hint, and a strict loss rejection carried a redundant human loss line meant for partial conversion. The separate ES-1 test fixture now exercises the specified language and cache evidence; production does not translate provider prose. No open R3 or reinforced privacy finding in the qualified Linux section. Native host and external-provider limits above still apply; leave issue #13 open for direction. [Reproduction and next action](R3.md).
