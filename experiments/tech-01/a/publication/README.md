# A2: GitHub connector publication and recovery

**Question.** Can the connected GitHub account transport two files together, including new binary PNG bytes, across add, update and removal without changing an unrelated tree entry? This is not a benchmark of connector capacity. The auxiliary branch is [`task/tech-01-a2-transport`](https://github.com/UserTxmi/Bedrock2Java/tree/task/tech-01-a2-transport). Its final **tree** equals the frozen base; retain the branch's commit history as evidence.

## Inputs and prior art (P01)

- The frozen section head and research base both equalled `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`. No A2 auxiliary ref existed at preflight. All 27 entries passed `sha256sum -c SHA256SUMS` from `docs/research/TECH-01`.
- ENV-01 A, B and C had demonstrated authenticated GitHub API publication of individual text reports, not multi-file transactions or new binary bytes. The explicit D116 authorization makes this a separate trial.
- Reused the [official GitHub blobs](https://docs.github.com/en/rest/git/blobs), [trees](https://docs.github.com/en/rest/git/trees) and [refs](https://docs.github.com/en/rest/git/refs) interfaces. The existing connector provides all necessary operations; no custom credential or write client was introduced. In the [reference toolkit](https://github.com/UserTxmi/Bedrock-Port-Toolkit/tree/1bff68b54b457e1f44313786a6a34a3035e6f7e7), a scoped Python-source search at that revision for GitHub Git Data API strings found no applicable publisher. This was not an audit of that repository.
- The frozen, original Ruby/Azure 16×16 PNGs supply synthetic pixel data. Inserted a valid, benign PNG `tEXt` chunk before `IEND` containing `Comment\0TECH-01 A2 original transport copy: <color>`. Git's object listing confirmed **none of the four test blobs** was reachable from the frozen base. See `expected()` in [verify.py](verify.py). The UTF-8 text includes a middle dot and trailing LF. No game files, caches, third-party code, machine details or credentials were transported. Fixture code is project-authored; the verifier uses Python's standard library and Git, with no vendored dependencies.

## Procedure and observed transactions

All dates are 2026-12-18 UTC. The worker began at 21:48:39 and completed fresh-checkout byte checks at 21:51:50. The authenticated connector returned `UserTxmi`. That principal is not a separate identity for DOT 01. The working protocol:

1. Confirm the expected object IDs, the branch does not exist, and the change paths are restricted to `experiments/tech-01/a/transport-copy/{note.txt,pixel.png}`. Create the **single authorized auxiliary ref** at the frozen commit. In an independent local worktree stage only those paths and use `git hash-object` and `git write-tree` to derive expected blobs and full root trees.
2. For each addition/update, send text via UTF-8 and original PNG bytes via base64 to `create_blob`. Require the returned IDs to equal both locally computed blob IDs. Send both entries as mode `100644`, type `blob` in a **single tree** based on the current parent's root tree. To remove, submit `sha: null` only for the same two tracked test paths. No other path is deleted.
3. Before advancing the ref, match the entire returned root tree to the independently staged root tree. Create a one-parent commit. Independently GET the Git commit by immutable SHA and verify the tree and **only** parent. Advance only the auxiliary ref with `expected_sha=<observed-parent>` and `force=false`. Read the ref back with native `git ls-remote` after **each** advance. If a head/tree differs, stop and recover; do not repeat the write blindly.
4. Clone the auxiliary branch into an empty directory, check out each revision, reconstruct expected bytes from the frozen source icons, and compare Git object bytes **and actual checkout bytes**. The final restored tree matches the entire frozen base, not merely this directory. The transparent PNG and text were updated and removed only on the auxiliary ref, never from the source fixtures.

| Transition | Commit UTC | Published commit | Transferred files |
|---|---|---|---|
| add | 21:50:21Z | [`9ce3a3442f124444ee28e842606d404677dbb09c`](https://github.com/UserTxmi/Bedrock2Java/commit/9ce3a3442f124444ee28e842606d404677dbb09c) | 29 B UTF-8 + 190 B PNG |
| update | 21:50:56Z | [`7f64bc6c7ee7db7e44cebd2fb5ad2910e10d1255`](https://github.com/UserTxmi/Bedrock2Java/commit/7f64bc6c7ee7db7e44cebd2fb5ad2910e10d1255) | 30 B UTF-8 + 191 B PNG |
| remove | 21:51:09Z | [`3f9f9484ab9af1a649b9d10650df6f7f70a521c5`](https://github.com/UserTxmi/Bedrock2Java/commit/3f9f9484ab9af1a649b9d10650df6f7f70a521c5) | Two deletion entries; no file content |

[objects.json](objects.json) lists full expected parents, full-root tree IDs, Git blob IDs, raw byte counts and SHA-256 digests.

## D108 checks

| ID | Observable criterion | Result | Direct evidence and boundary |
|---|---|---|---|
| A2.01 | Base and frozen manifest match before publication. | PASS | Assigned head and target at frozen commit; 27/27 checksums; no existing auxiliary ref. |
| A2.02 | Scoped auxiliary ref starts from the frozen commit. | PASS | Branch creation as `UserTxmi`; independent native ref read returned exact base. |
| A2.03 | Add both new files in one transition. | PASS | Two local blob IDs, full tree, one parent and remote ref all matched; 219 B total. |
| A2.04 | Update both files in one transition. | PASS | Both payloads changed; two new blob IDs, full tree, one parent and remote ref matched; 221 B total. |
| A2.05 | Remove only the disposable pair in one transition. | PASS | Diff exactly the two paths; remote root tree equals the frozen base tree. |
| A2.06 | Every revision has the expected parent; no force update. | PASS | All three native/REST parent lists had one expected parent; each update supplied that SHA and `force=false`. |
| A2.07 | A fresh Git clone reproduces the files byte for byte. | PASS | All three revisions checked out cleanly; byte comparisons, SHA-256, blob IDs, modes and full trees matched. |
| A2.08 | Larger objects, many-file throughput and sustained rate limits. | UNTESTED | Largest single payload: 191 B. No scale or elapsed-throughput claim. |
| A2.09 | Detect an actual simultaneous remote writer/branch conflict. | UNTESTED | No competing writer targeted this branch. Sending `expected_sha` does not test an actual conflict. |
| A2.10 | Native authenticated Git push on the current host. | UNTESTED | Outside this API test; ENV-01 observed no usable shell authentication. |

## Read-only reproduction

Requires Git and Python 3. Run on a fresh clone of the auxiliary branch, using the verifier from the **section PR** (the evidence script intentionally does not live on the disposable branch). The following Linux shell example checks out only the fresh clone. It does not update any remote ref.

```sh
CHECK=/path/to/section-checkout/experiments/tech-01/a/publication/verify.py
git clone --single-branch --branch task/tech-01-a2-transport https://github.com/UserTxmi/Bedrock2Java.git audit-a2
python3 "$CHECK" audit-a2 --worktree remove
git -C audit-a2 switch --detach 9ce3a3442f124444ee28e842606d404677dbb09c
python3 "$CHECK" audit-a2 --worktree add
git -C audit-a2 switch --detach 7f64bc6c7ee7db7e44cebd2fb5ad2910e10d1255
python3 "$CHECK" audit-a2 --worktree update
git -C audit-a2 switch --detach 3f9f9484ab9af1a649b9d10650df6f7f70a521c5
```

Disabling line-ending translation (e.g. clone with `git -c core.autocrlf=false clone ...`) retains raw LF on platforms configured to rewrite checkout text. Windows execution of this verifier is UNTESTED. All remote publication in this test used the existing connector without moving credentials to a shell. API readback and public native Git recovery are distinct observations. No release, merge, protected-branch or maximum upload capability was tested.
