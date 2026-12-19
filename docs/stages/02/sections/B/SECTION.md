# SECTION · E02-B

## ID and DOT

DOT 02 · source reader and inventory. Delegate technical execution. Rotation does not authorize integration or edits to shared files.

## Goal and inputs available at base

Consume [I-AB](../../CONTRACTS.md) and emit I-BC independently, using shared Views and expected Inventory values. No filesystem or network. Report every leaf with provenance and distinguish file from definition counts without judging convertibility or resolving dependencies.

## Allowed and excluded paths

Only `bedrock/`, `analysis/`, `docs/stages/02/sections/B/`. Preserve E01 conversion analysis, no shared or sibling files, product build, game, CI or real add-on copies. Coordinate internal typed records, parser budgets and ownership among B1–B3 before writing. Never load test data in production.

## Task graph and review plan

[B1, B2 and B3 ready; B4 after all three](TASKS.md). Non-author R3 review of contracts before implementation, parsing limits, provenance, inventory and regression evidence. Stop affected work on silent omission, guessed version, arbitrary winner, unsafe read or contract gap.

## Independent acceptance commands

[Setup](../../TOOLS.md), `./gradlew --offline --no-daemon -Psection=B :analysis:inspectBase` then `./gradlew --offline --no-daemon -Psection=B -Pdelivery=true check`. Mutate fresh Views including pack names, sort order, wrappers, module vs header, hostile inputs and definitions; no external paths.

## PR target

`section/02-b` → `stage/02` draft. One section writer, English technical records, Spanish summary, verified remote SHA. No merge.
