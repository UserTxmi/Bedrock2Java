# Bedrock2Java

An open-source project to convert one Minecraft Bedrock add-on into a playable Java Edition mod, editable sources and a compatibility report.

**Planning baseline · Phase 00.10.** No converter, Gradle wrapper, CI deployment or playable artifact exists yet. The next activity is ENV-01. The director must separately commission TECH-01 and each implementation stage.

## Start here

- Director — [Spanish start guide](INICIO_ES.md)
- DOT coordinators — [operating rules](AGENTS.md) and [ENV-01](docs/env/ENV-01.md)
- Contributors — [workflow](CONTRIBUTING.md), [architecture](ARCHITECTURE.md), [engineering standards](ENGINEERING_STANDARDS.md), [testing](TESTING.md) and [security](SECURITY.md)
- Planning — [roadmap](ROADMAP.md), [decisions](docs/DECISIONS.md), [architecture record](docs/adr/0001-pipeline.md), [research](docs/RESEARCH.md), [dependencies](docs/DEPENDENCIES.md) and [debt](docs/TECHNICAL_DEBT.md)
- Stage preparation — [template instructions](docs/templates/README.md) and [glossary](docs/GLOSSARY.md)

## Scope

Fabric first, one pinned Java Edition target, Linux and Windows. Support related behavior and resource packs as one logical input. Accept unpacked directories, ZIP, MCPACK and MCADDON. Start with CLI and add a preliminary desktop interface after H02. Preserve appearance and explain every known fidelity loss.

[Bedrock-Port-Toolkit](https://github.com/UserTxmi/Bedrock-Port-Toolkit) is a reference. Check each reused component and its notices. Keep this repository independent.

[Apache License 2.0](LICENSE) covers the project. Supply only redistributable examples. Keep private inputs and generated private content outside public branches and artifacts.
