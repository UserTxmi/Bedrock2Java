# SECTION · E01-B

## ID and DOT

DOT 02 · Bedrock and analysis.

## Goal and inputs available at base

Analyze immutable snapshots without filesystem access, return a typed plan or actionable rejection. Use [contracts](../../CONTRACTS.md), [tools](../../TOOLS.md), Vectors.input, item source examples and plan oracles in tests only. Declare internal source DTOs and boundaries once before splitting independent work. No production import from test code.

## Allowed and excluded paths

Only `bedrock/`, `analysis/`, `docs/stages/01/sections/B/`. No root edits or shared code, fixtures, workflows, host, CLI, Fabric or build implementation. Keep B1 file parsing and B3 image code in distinct areas. No original directory handles.

## Task graph and review plan

[B1, B2, B3 independently → B4](TASKS.md). R3 independent review of parser budgets, references, precision, diagnostics and IR isolation. Stop affected work if contracts need revision. No permissive fallback except the frozen one.

## Independent acceptance commands

`./gradlew --no-daemon -Psection=B :bedrock:check :analysis:check` then add `-Pdelivery=true`. Test fresh mutated in-memory snapshots, PNG and duplicate-key negatives, bounds, no filename or fixture branching. Compare actual plans including PNG bytes and all diagnostics.

## PR target

`section/01-b` → `stage/01` draft, verified head and English technical report. Maintain STATUS, BLOCKERS and REPORT, include reviewer role and evidence. No merge.
