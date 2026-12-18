# C6 · independent compiler-side review of C2

Reviewer `TECH-C1-PLATFORM` did not author the emitter. Reviewed C2 task commit
`51b03558f7d97142cb4f40e289d80f11fe6dd27d` and the verified C1 control template.
Preliminary source review and clean tests ran while the C5 worker finished. Formal
review closed after C5 reported its runtime results, at 21:57 UTC, 2026-12-18.

| Criterion | D108 | Independent evidence |
|---|---|---|
| Review trusted inputs to packaging | PASS | The packaging script uses exact SHA-256 pins for Jackson/JavaPoet and exactly nine template resources. Recomputed every template digest before build: 9/9 OK. |
| Independently reconstruct emitter.jar | PASS | An empty dependency cache and new output path produced 746782 bytes, SHA-256 `a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8`, identical to C2. |
| No Minecraft bundled in emitter | PASS | Actual archive: 271 entries; exactly 9 under `template/`; the stock Gradle wrapper was the sole nested JAR. No `net/minecraft/` packages or game assets, and third-party component licenses/notices present. |
| Repeat bounded synthetic CLI checks | PASS | Ran `python3 tests/EmitterTest.py NEW_EMITTER_JAR FROZEN_CASES` against the independent rebuild. 59/59 passed; per-assertion list in [C2 results](../emitter/RESULTS.md). |
| Code review of untrusted input boundary | PASS (review) | Reviewed strict duplicate-aware JSON tokens, exact keys, types, bounds, UTF-8, deterministic path segments, static filename/PNG digest and bounded pixel decode; JSON/Java/HTML output paths keep untrusted text out of executable syntax. No input or generated build is executed by emission. |
| Review destination isolation / preservation | PASS under documented precondition | Refuses an existing output, overlapping paths and symlinks. Plans all bytes first; creates new owned output only and deletes only files it created on ordinary failure. It is not an atomic publication protocol for readers. Operator-controlled, stable input/output parents are a precondition, not protection against a hostile process changing ancestors concurrently. |
| Verify a novel non-fixture ID | PASS | New synthetic copy used `forest_items:food/berry`. Model/texture/definition paths retained the nested item path; `item.forest_items.food.berry` held the expected value. |
| Preserve Unicode display name | PASS | Input `Arándano azul “claro”` survived exact language JSON comparison in the compiled archive. |
| Propagate max stack 64 into compiled code | PASS | New instance passed 64 directly to `stacksTo` in the independent `javap` inspection; no fixture branching needed. |
| Compile and inspect additional sample with real dependencies | PASS via alternative | Stock Gradle Java offline + JDK 25 + 56 pinned real artifacts. Extra sample JAR `2c36e325cc107a74c735bfa896a6dd83693f739ee5a9b3692a9cab0aee2532d5`; exactly 7 files, common entrypoint and no bundled game. Not a Loom build. |
| Run novel sample in the game | UNTESTED | Outside this independent review; registration evidence for the approved samples is reported in C5. |
| Stress test hostile concurrent filesystem mutation | UNTESTED | Not an accepted deployment model; use fresh operator-owned private parents. No absolute guarantee against hostile races is claimed. |
| Windows implementation equivalence | UNTESTED | Portability guards and launch scripts reviewed; no Windows runner used. |

No release-blocking defect found in the reviewed Linux synthetic emitter scope. No compiler
or project-emission claim changes the documented Loom/graphics/server/acceptance limits.
No external review approval was submitted on GitHub. No binary inputs or outputs from this
review were added to the repository.
