# D124 | Integration revision manifest

## Integrator and base

DOT 01, same authorized Linux cloud; single publisher. Previous integration ref and unchanged target `research/tech-01`: `341a36ad1bb246c83429bcca4e02ef14f1eb56ef` (full tree `d1784007214412655f493694eed457d51e6a54ac`). No existing integration branch or PR was recreated. See [REPORT.md](REPORT.md) for the director-readable outcome, the independent reviews, and the boundaries of each stage.

## Section PRs and contract/regression results

[INPUTS.json](INPUTS.json) lists the three source commits, trees, paths, open draft PRs and file counts; all merge SHAs are null. The ephemeral A+B+C source subtree was `aae5e5196819d1ad07f48adfdd61e82e2b96fb73`. A and B/C tests are measured in [evidence/](evidence); the independent run also reconstructed both composition JARs. No commit in this publication has a section commit as a parent. See [REPORT.md](REPORT.md) for the seven integration cases and [I4.md](I4.md) for *attempted* versus *omitted* builds.

## Tested candidate and evidence-only delta

The immutable public, runnable-only checkpoint is **`747e78d99a3e93e807a55fff821ec586ea8c47fb`**. Four scripts, all mode `100644` (invoke with Python/Bash), form its integration tree `e5032a1c0c01d3f1211fdd142b7cf9b7aa986ca3`; full repository tree `4234e0a2d556e87963471469899b608f157e19b0`. The numeric commit IDs of the local and published carriers can differ due to parentage, author and timestamp; **their full tree, four file modes, four Git blob OIDs and SHA-256 digests match**. Local final runnable checkpoint `5e35356611b32c8dab1ae640780f3e5a518d3614`. Early assembly/case/component tool revision `32c8777cda0ec0eb2261b47ff7dea04619de51f6` plus independent dispatch revision `54e9b6ec747be9f9c2269106fb02a089f17f17b9`; file content IDs are the experimental binding (INPUTS.json). The evidence commit adds only Markdown, JSON and SHA256SUMS. The immutable final commit/tree and PR link are reported **externally** to avoid self-referential claims. No code or input changed after the tested tools; unexecuted portions of these programs are not represented as tested functionality.

On a clean checkout, from the repository root:

```bash
HERE=experiments/tech-01/integration
git rev-parse HEAD
git rev-parse 'HEAD^{tree}' "HEAD:$HERE"
git diff --name-status 341a36ad1bb246c83429bcca4e02ef14f1eb56ef HEAD
git diff --exit-code 747e78d99a3e93e807a55fff821ec586ea8c47fb HEAD -- "$HERE"/*.py "$HERE"/*.sh
(cd "$HERE" && sha256sum -c SHA256SUMS)
(cd docs/research/TECH-01 && sha256sum -c SHA256SUMS)
```

The first diff must show only additions in this directory, never any A/B/C subtree, workflow, fixture or binary. The second diff must be empty. Local access to private scratch files is not required to review the PR. Rebuild rather than fetching unpublished JARs; outputs are not a release. The [runbook](RUNBOOK.md) describes reconstruction and how to recover from interruption.

## Director acceptance and tag

Not requested and not granted. The single proposed draft targets `research/tech-01`, not main. No merge, official acceptance, tag, release, game session or E01. See [BLOCKERS.md](BLOCKERS.md) for what needs new authorization.
