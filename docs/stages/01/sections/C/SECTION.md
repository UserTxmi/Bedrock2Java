# SECTION · E01-C

## ID and DOT

DOT 03 · Fabric and build adapter.

## Goal and inputs available at base

From validated plans, emit editable Fabric projects and return receipts for inspected production JARs. Use [contracts](../../CONTRACTS.md), [tools](../../TOOLS.md), Vectors.plan, verified official example and independent synthetic inspection controls. No input packs or A/B required. Fix internal generator, workspace and inspector handoffs before parallel edits.

## Allowed and excluded paths

Only `fabric/`, `build-adapter/`, `docs/stages/01/sections/C/`. No shared code, root changes, workflows, profiles, captured game data, cache, binary commits or sibling dependencies. Separate process adapter and inspector files. Do not run input code or unreviewed builds.

## Task graph and review plan

[C1, C2, C3 independently → C4](TASKS.md). R3 independent; R4 reinforced for processes, environment, cache trust and containment. Report blocked host capabilities without disabling security. Do not launch Minecraft or accept agreements.

## Independent acceptance commands

`./gradlew --no-daemon -Psection=C :fabric:check :build-adapter:check` then add `-Pdelivery=true`. Supply separate documented positive isolated Loom tests with actual plan builds when authorized cloud capabilities permit. No live game dependency in ordinary unit checks. Report exact failures and missing evidence.

## PR target

`section/01-c` → `stage/01` draft, verified head and English technical report. Maintain STATUS, BLOCKERS and REPORT, include reviewer role and evidence. No merge.
