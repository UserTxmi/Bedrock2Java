# INTEGRATION · E01 · accepted scope and stage consolidation

Final update · 2026-12-19 UTC. D146 completed five merges including #17, then stopped after two HOST-001 app failures on unsupported Btrfs test inputs. D147 used the same tree with separate read-only tmpfs examples: 779 passed including both app cases, four conditional skips, zero failures, installation 13/13 and 39 output files equal to D140. D148 merged [#18](https://github.com/UserTxmi/Bedrock2Java/pull/18) at `b84f37c21bebed761c1a70ed624197c274d395d1`, tree `30218b27106800f829056b5493cf765d097d2492` identical to tested `stage/01` head `e84060a8ea1a64297c3d70e5cb2ec6f7bfb8e14b`. D149 annotated `stage-01` on that merge. No Release. The earlier cutoffs below are historical.

Cutoff: 2026-12-19 20:43 UTC, after four stage merges and before the documentation PR and final regression. This supplements the original D130 checklist below and the experimental [DOT 01 report](integration/REPORT.md). That report used an empty cache; it does not claim successful product builds. D145 accepted the later private candidate, not the experimental branch in isolation.

## Identity and review

Frozen base `047789f07fec1e801d27ca622004c34acd553138`. Each merge in D146 has the previous stage tip and the audited head as its two parents. Exact paths, modes and blobs matched the predicted cumulative trees.

| PR | Audited head | Stage merge | Result tree |
|---|---|---|---|
| #10 A | `591a72ecd9267b6bc1ca438a9512d61f80dd6a15` | `e50ba0744717042d459d14bec64aeed15b0b455f` | `924bb1948bb45b50a95a2546481335d41090d332` |
| #11 B | `4780d2ab4c973b87288ab05e146fdd1d1e67b27f` | `db9e047f12fa252e39bb3ad8f53e1b2020ff4c18` | `8513791d06cc80afe213b80b6ade671b3e4f3022` |
| #12 C | `7b08e8763bb787df8ccd0f98d0b361b8a5d2c371` | `22a2df5a3485cfeb0c60c74ae71ba76d70a93be2` | `ef8089e71d26eda7d10dff1cbcce272e648eb607` |
| #16 integration records and harness | `d0dd3c6519e2fa28e9ad5510d644c79ebc189659` | `db07ce65c897333c59f5d6707ec7c24cf35bcf3a` | `4cb7b7e319206a8221382f1b06fb3cf1cbc864bd` |

## Evidence by layer (D108)

| Criterion | Observed | Result |
|---|---|---|
| Composition | 278 paths with A+B+C, 308 after adding 30 integration paths. D139 reported 779 delivery tests passed, four skipped. Section review evidence is not a GitHub approval. | PASS for composition; tests reported by integrator |
| Editable output | D136 rebuilt Lima unchanged and edited from 12 to 3 with the pinned operator and kit. D144 matched both 14-file projects. No standalone wrapper-only rebuild claim. | PASS within that scope |
| Installed offline conversion | D140: nine builds, eight SUCCESS, one PARTIAL for explicit glint loss; nine expected negative outcomes including strict rejection. Corrected Spanish reports after D138. | PASS |
| First connected conversion | D142 stopped at object 69 (CACHE-001). D143 retrieved all four selected objects with both clients. D144 completed all 269 objects in a fresh run. | FAIL D142; PASS D143 and D144; recovery UNTESTED |
| Warm conversion | D144 without offline flag: 269 verified objects reused, zero network attempts observed at the relay. | PASS |
| Manual gameplay | D141: both stack sizes, name, icon, singleplayer persistence, authenticated local dedicated server with one player, reconnect and restart. D144 mods matched byte for byte. | PASS, director confirmed |
| Native Windows, direct Btrfs conversion, physical disconnection, two players, client/server GameTests, original Bedrock execution, full performance profile | No such qualification. Reject unsupported hosts before input access. | UNTESTED |

Private Linux x64, tmpfs, Temurin 25.0.5.1+2, Gradle 9.8.2, Loom 1.19.6, Minecraft 26.3, Loader 0.20.1, Fabric API 0.169.0+26.3. SHA-256 of the [13-file installation manifest](integration/D139-INSTALLED.SHA256): `3232b3d69935aa915fcbe0d345f5a362ce9519a8e2e8423848e6af6bf2df304e`. Mod SHA-256: Lima 12 `476b82819bcdf620972ca116fa59046077513b0f18cd756f5ee512bc449eb527`; Lima 3 `37c84ba3dc8676d06c227664445caba649386b3871ddd8ecb5d3963c709f8af4`. No private binaries included. D145 is not authorization for further runs, agreements, main integration, tagging or distribution. See [Spanish acceptance](ACCEPTANCE_ES.md).

---

## Historical D130 checklist · superseded status, retained for traceability

## Integrator and base SHA

DOT 01 coordinates only upon separate instruction. Freeze full preparation SHA from assignment and each audited head, merge base and tree before integration. One assembly writer. Never infer approval from this checklist.

## Section PRs and merge SHAs

A, B, C: pending draft PRs to stage/01, no merges authorized. Review paths and independent assessments. Re-audit new commits. No shared fixes inside section branches.

## Contract checks and regression results

Pending. Run all provider checks, actual distribution with real providers only and no vectors in runtime classpath. Apply T01–T14 where relevant. Use clean roots for Ruby, Azure, Ruby 5, Lima, Lima 3 and a further unannounced change; check glint both modes, Missing, existing destination, late failure, hostile inert inputs, cancellation and two writers. Compare generated source and resource hashes across paths. Record cold/warm/offline and physically disconnected tests separately. Verify containment and resource measurements per OS. Capture observed evidence only. Native Windows, gameplay, GameTests and two clients are distinct rows.

## Candidate tree, SHA and hashes

Pending. Record exact distribution and dependency identities, modes, input and output manifests, UTC measurements, license and isolation review, limitations, recovery and Spanish guide. No past binaries or test doubles. Obtain any separate run authorization first.

## Director acceptance and tag

Pending. Acceptance, main integration, tag and public Release are separate decisions.
