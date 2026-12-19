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
