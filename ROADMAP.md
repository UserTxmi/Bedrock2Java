# Bedrock2Java roadmap

Approved scope · 2026-12-18 · D91–D100. H00 accepted (D101, D129). [E01](docs/stages/01/STAGE.md) accepted for the tested Linux x64 profile (D145), integrated and tagged `stage-01` (D148–D149). Native Windows remains a product target, not a qualified platform. [E02](docs/stages/02/STAGE.md) is the current increment (D150), not accepted.


## H00 · Foundations


1. ENV-01 — Compare three independent cloud reports, including clean Git round trips and viable alternatives for missing resources.
2. TECH-01 — Demonstrate add-on to installed mod with a pinned target, generated sources, Linux/Windows checks, cache replay, client and dedicated server. Record measurements and failures. Reuse only reviewed results.


## H01 · Core converter

- **E01 · Minimal complete conversion** — Generate an editable project, install the JAR and obtain the custom item in singleplayer and on a dedicated server.
- **E02 · Pack inspection** — Compare the inventory and missing dependencies of a real add-on across supported layouts.
- **E03 · Items and textures** — Obtain localized items and check icons and stack limits.
- **E04 · Basic blocks** — Place, break and collect cubes with distinct face textures.
- **E05 · Recipes and loot** — Craft, smelt and check block drops against expected counts.

## H02 · Functional content

- **E06 · Weapons and tools** — Mine and attack, then compare durability changes.
- **E07 · Armor** — Equip pieces and verify protection and conventional equipped textures.
- **E08 · Consumables** — Consume food and verify effects and returned items.
- **E09 · Advanced blocks** — Rotate blocks and verify states, collision and interaction.
- **E10 · Sounds and particles** — Trigger mapped events and compare the sound and visual response.
- **E11 · Conventional consolidation** — Play a mine-to-craft-to-equip loop with a mixed pack.

## H02 exit · Preliminary desktop interface

**UI-01** · Approved insertion under D96. This provisional identifier preserves E01–E53. Treat it as a separately verifiable increment between E11 and E12. Open a pack, select output, inspect, convert, view progress and open the JAR folder and HTML report. Compare against CLI output using the same engine.

## H03 · Advanced visuals

- **E12 · Geometry** — Inspect a converted model against a reference with known pivots and UVs.
- **E13 · Modeled blocks** — Place and rotate furniture and verify bounds.
- **E14 · 3D items and equipment** — Compare held and worn views.
- **E15 · Basic animation** — Trigger an animation and check timing.
- **E16 · Visual MoLang and controllers** — Change a condition and verify transitions.

## H04 · Living entities

- **E17 · Basic entities** — Summon a textured creature.
- **E18 · Movement and attributes** — Check health, speed, gravity and damage.
- **E19 · Entity animation** — Observe idle, walking, attack and death clips.
- **E20 · Basic AI** — Compare passive, neutral and hostile responses.
- **E21 · Dynamic components** — Trigger a transformation and verify new behavior.
- **E22 · Advanced interaction** — Test supported taming, breeding and following.
- **E23 · Spawning and loot** — Find natural spawns and verify drops.
- **E24 · Creature consolidation** — Run a multi-creature pack in multiplayer.

## H05 · World content

- **E25 · Structures** — Place a converted Bedrock structure by command.
- **E26 · Advanced structures** — Verify containers, orientations and block states.
- **E27 · Resource generation** — Discover custom ore in new chunks.
- **E28 · Vegetation** — Locate trees and plants in suitable terrain.
- **E29 · Structure generation** — Find a generated building during exploration.
- **E30 · Biomes** — Enter a custom biome and verify its expected features.
- **E31 · World consolidation** — Explore a world combining the supported systems.

## H06 · Dynamic systems

- **E32 · Complex events** — Trigger and trace a chain of component changes.
- **E33 · Advanced MoLang** — Compare expression outputs on controlled inputs.
- **E34 · Functions and commands** — Execute translated functions and check effects.
- **E35 · JavaScript analysis** — Inspect dependencies and unsupported calls without running input scripts.
- **E36 · Script API patterns** — Use a supported scripted item and observe translated behavior.
- **E37 · Persistent state** — Restart the server and check stored values.
- **E38 · Menus and interactions** — Complete a supported menu action and verify server state.
- **E39 · Dynamic consolidation** — Exercise a mixed sequence of events and persistence.

## H07 · Complete add-ons

- **E40 · Multiple families** — Play through a mixed add-on and compare its inventory with the report.
- **E41 · Complex dependencies** — Follow cross-references and diagnose missing resources.
- **E42 · Coexistence** — Install two independently generated mods together and test collisions.
- **E43 · Advanced modes** — Compare strict and permissive results from the same input.
- **E44 · Recovery** — Convert valid subsets and inspect itemized omissions.
- **E45 · Performance** — Measure large inputs with cold and warm caches.
- **E46 · Corpus validation** — Reproduce a compatibility matrix by family and evidence level.

## H08 · Desktop product

- **E47 · Desktop integration** — Open real add-ons in the expanded UI and inspect the analysis.
- **E48 · Options** — Change target configuration and dependencies and verify the plan.
- **E49 · Progress and cancellation** — Cancel a long conversion and verify clean output.
- **E50 · Compatibility explorer** — Trace a limitation to a source property.
- **E51 · Distribution** — Install on clean Linux and Windows systems.
- **E52 · End-user verification** — Complete a first-use conversion and cached offline replay.
- **E53 · Stable candidate** — Repeat release acceptance and request explicit publication approval.

## Continuous checks

Track safety, provenance, determinism, client/server parity, collisions, Linux/Windows and regression coverage from the first increment. Keep strict/permissive behavior visible from the first partial conversion. Reassess after each milestone. Alpha at H02 and Beta at H07 are possibilities only. NeoForge, multiple Java targets, AI assistance and external plugins remain outside the 1.0 commitment.
