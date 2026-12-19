# INTEGRATION · D139

## Integrator, immutable inputs and stage

DOT 01. The current round continues [draft #16](https://github.com/UserTxmi/Bedrock2Java/pull/16) without branch recreation or merging. Pinned recovery:

| Ref / PR | Exact commit | Complete remote Git tree | Meaning |
|---|---|---|---|
| stage/01 | `047789f07fec1e801d27ca622004c34acd553138` | `376ec568a2b170e0dd7834267bb12e8247cab47f` | frozen base/common ancestor |
| task/01-integration #16 | `dd9afc252cc5bf823f0ac05e82bbf548b828e417` | `0ab05938236e092a0c03d9a8ede0b71f1965fb6c` | D137 predecessor, not an input product |
| section/01-a #10 | `591a72ecd9267b6bc1ca438a9512d61f80dd6a15` | `924bb1948bb45b50a95a2546481335d41090d332` | A R3, 55 changed paths from stage |
| section/01-b #11 | `4780d2ab4c973b87288ab05e146fdd1d1e67b27f` | `53e9a5a79a582c38b85a6d92aaf6f7805c9fe134` | B R3, 46 |
| section/01-c #12 | `7b08e8763bb787df8ccd0f98d0b361b8a5d2c371` | `cff06116590c5a952adca6335b7290eaed034795` | C R5, 90 |

Changes are pairwise disjoint: 178 additions and 13 modifications over 100 files at base. **No merge SHAs**. e01/v1 and sections are not altered. The user-facing bytes in this round come from a fresh installation, not direction's earlier campaigns or outputs.

## Test and candidate identities

- Resulting **disposable composition**: `ef8089e71d26eda7d10dff1cbcce272e648eb607`, 278 files, all verified before bootstrap or harness. Not the PR tree.
- **Integration recipe and harness subtree**: `df6b02bd7cd66c85abdab15e57d03bee173b4898`, 16 text files, [portable manifest](D139-HARNESS.SHA256) SHA-256 `3e05a624f730856dd6da77ca1f548b1e6fafffeec120ff1792251e8f6ba2e510`.
- **Private installation**: [13-file digest manifest](D139-INSTALLED.SHA256), SHA-256 `3232b3d69935aa915fcbe0d345f5a362ce9519a8e2e8423848e6af6bf2df304e`. **Development inputs**: [nine verified archive/JAR digests](D139-TOOLS.SHA256), manifest `6192d2099402a8db3128e2e069730a95227abc8277775a3ded13a741798d52ef`. These are not product hashes.
- [D108](D139-CHECKS.tsv), [16 cases with both passes and detailed controls](D139-I2.tsv), [old/new checker comparison](D139-NEGATIVES.tsv), [runbook](../../../../integration/01/README.md).
- The final remote commit and whole publication tree must be read back from #16 and a fresh clone after publication; they cannot identify their own contents in advance. No releases or binaries.

## Acceptance and tag

None. D139 covers real Spanish reports, including a deliberately empty offline cache, and separate test doubles for controlled error handling. It does not establish completed conversion, support for every Spanish message or every platform, or acceptance.

---

**Historical D137 record (unchanged below).** Commands and positive prerequisites in the historical text are not D139 instructions. [Original immutable record](https://github.com/UserTxmi/Bedrock2Java/tree/dd9afc252cc5bf823f0ac05e82bbf548b828e417/docs/stages/01/integration).

# INTEGRATION

## Integrator and base SHA

DOT 01, D137 only. Existing `task/01-integration` was recovered at frozen `stage/01` `047789f07fec1e801d27ca622004c34acd553138` (tree `376ec568a2b170e0dd7834267bb12e8247cab47f`). A single writer owns publication. Remote scope is these records and `integration/01/`, never a materialized composition.

## Section PRs and merge SHAs

| Frozen draft | Commit | Complete tree | Scoped changes |
|---|---|---|---:|
| [A #10](https://github.com/UserTxmi/Bedrock2Java/pull/10) | `6f86153382fedcacb37d3bc5077c96e05956f2c9` | `f9550bef74080c551c0135d067e0c7db527e386b` | 51 |
| [B #11](https://github.com/UserTxmi/Bedrock2Java/pull/11) | `1d78fb1e08d5721aa6e066b9a6b1153f2b566b5d` | `00e15dee442ff0e78824173ff745c7b25046abac` | 36 |
| [C #12](https://github.com/UserTxmi/Bedrock2Java/pull/12) | `2b7c631c07095362f6bf9447de9bc903c3ad74f8` | `7a3e78ee22873ff938e1534038e26b5a9d9dc619` | 86 |

There are **no merge SHAs**. Each source has the frozen common ancestor; 160 additions and 13 modifications are pairwise disjoint. The fixed integration contract/ports were not changed.

## Contract checks and regression results

See [D108 by criterion](CHECKS.tsv), [case ledger](I2-CHECKS.tsv), [technical report](REPORT.md) and [external runbook](../../../../integration/01/README.md). Real providers agreed on rejections and generated source/resource expectations. The operational CACHE-001 case ends FAILED, not SUCCESS or completed PARTIAL. Call counts come from a separate pass-through test, not CLI exit codes. Negative operational reports live separately from absent final output.

## Candidate tree, SHA and hashes

* **Disposable complete section composition** (before tools): `ff9e72ec346c9bce33a851f2b47c7d1bd9bb1879`; 260 files.
* **Published recipe/test harness tree**, `integration/01`: `199d2ebc0a396e57bb8c3632fe4d46c0eb0af202`; 13 text files. Portable [harness manifest](HARNESS.SHA256) SHA-256 `60cb4b2211d76b40ad6797969e1be0a5ad42f7fe50670a883f2459d2e7f4768d`.
* **Private installed file manifest**, not a Git tree: `9f5caaeb7d4c1a110fe554dfc7411308c3a991c7a5aac09201e1d3106a855116`; [all 13 file digests](INSTALLED.SHA256). No binaries are in this PR.
* The publication commit and full publication tree identify this integration branch (not the 260-file composition). Read them from the draft PR or `git rev-parse HEAD HEAD^{tree} HEAD:integration/01` on a fresh checkout; the final remote SHA/tree are reported separately to the director rather than embedded self-referentially.

## Director acceptance and tag

None. No section repaired or merged, no tags, binary uploads, CI changes, Actions dispatch, game or E02. A decision on a real Lima run requires both [remaining prerequisites](BLOCKERS.md).
