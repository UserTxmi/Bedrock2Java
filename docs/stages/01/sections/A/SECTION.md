# SECTION · E01-A

## ID and DOT

DOT 01 · application and host. Section only; later integration not authorized.

## Goal and inputs available at base

Expose one usable command, safe intake/publication and intelligible reports. [Contracts](../../CONTRACTS.md), [tools](../../TOOLS.md), examples, golden plan, injected analyzer/backend and synthetic receipts. Work without B or C. Production packaging must accept the eventual real provider classpath without shipping test doubles.

## Allowed and excluded paths

Only `app/`, `host/`, `docs/stages/01/sections/A/`. No root edits or shared code, fixtures, workflows, other modules or profiles. Host owns private staging and policy. C owns internal build process containment and inspection; A verifies returned outputs. Specify host handoff in A records before concurrent writes.

## Task graph and review plan

[A1 and A2 independently; A3 after A1; A4 after A2 and A3](TASKS.md). R3 independent; R4 reinforced on all filesystem and process boundaries. Stop affected work on unsafe fallback or interface gap, report to direction. Windows testing needs a real authorized host. No substitute claim from Linux.

## Independent acceptance commands

`./gradlew --no-daemon -Psection=A :app:check :host:check` then add `-Pdelivery=true`. Add tests proving actual CLI, reports, race protection, cancellation and private installation with injected test providers. Report both provider test and full behavior separately.

## PR target

`section/01-a` → `stage/01` draft, verified head and English technical report. Maintain STATUS, BLOCKERS and REPORT, include reviewer identity/role and evidence. No merge.
