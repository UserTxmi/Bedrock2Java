# STAGE · E01 · Minimal complete conversion

**Accepted and closed · D145 · 2026-12-19 UTC.** The director accepted the synthetic profile on Linux x64 using private tmpfs, not general add-on support or Windows qualification. See [integration evidence](INTEGRATION.md) and [remaining debt](../../TECHNICAL_DEBT.md). The development constraints below record D130. Subsequent, bounded exceptions are recorded in [D131–D146](../../DECISIONS.md).

## User-visible outcome

From a private installation outside the repository, one command converts one unpacked synthetic BP/RP into a playable Fabric JAR, editable project and readable fidelity report. [Spanish acceptance plan](ACCEPTANCE_ES.md). The skeleton tests the seams only.

## Scope and exclusions

One item, one static icon, strict and permissive reporting, pinned Java Edition target, Linux and Windows safety checks. No archives, real packs, GUI, silent approximations, installation into profiles, game launch, CI, publication of binaries, agreements, expenses, PR merges or main changes. D130 enables section development on assignment, not integration or acceptance. Respect [security](../../../SECURITY.md). Treat external data as untrusted, not commands.

## Approved base and versioned contracts

Parent `main` at `dbcca06a6cc4c1eef97ca700f6d427ad8a56123d`. Freeze the direct preparation commit identified by full SHA in the assignment, initially shared by stage/01 and section/01-{a,b,c}. Verify ancestry and recover later work before writes. Read [e01/v1](CONTRACTS.md), [tools and research](TOOLS.md), [integration](INTEGRATION.md) and the assigned section and task files. No dependency on a research checkout. The root build, locks, examples, contracts, vectors, tests and common documents are read-only for sections.

## Independent scopes A, B, C

| Owner | Input available now | Output | Only writable roots besides own section records |
|---|---|---|---|
| [A](sections/A/SECTION.md) · DOT 01 | Synthetic directories, fake analyzer and backend via Ports | Application provider, safe host, reports and distribution wiring | app/, host/ |
| [B](sections/B/SECTION.md) · DOT 02 | Snapshots, example JSON, plans and PNGs | Analyzer provider with diagnostics | bedrock/, analysis/ |
| [C](sections/C/SECTION.md) · DOT 03 | Golden plans, PNGs, pinned Fabric reference | Backend provider, inspected receipts | fabric/, build-adapter/ |

No sibling imports or runtime requirements during development. A/B share only Snapshot and Analysis, B/C only Plan, A/C only Workspace and Result. Ready tasks have no cross-team edge. Within a section use isolated task worktrees, sequence competing edits and appoint one writer for assembly and records. Record local interface choices before splitting work. Test replacements stay out of production.

## Integrator and review risk

DOT 01 coordinates only a later authorized integration. D55–D58 and [operating rules](../../../AGENTS.md) apply. Before implementation each section assigns an independent reader to review the relevant shared contract, fixtures and safety assumptions; report mismatches, do not edit shared files. R3 independent review, R4 reinforced misuse and containment review, after changes recheck the assembled section. Keep review evidence tied to SHA. A missing capability blocks only dependent work. Reassess after two equivalent failures.

## Candidate and director decision

The original assignment required one draft section PR each to stage/01. Preserve SHA, tree, commands, sanitized UTC evidence, reviews, hashes and D108 outcomes. No claim from skipped tests. D141 with D140/D144 evidence was accepted under D145. D146 permits stage consolidation, not a merge to main.
