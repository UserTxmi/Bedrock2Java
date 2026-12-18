# Target architecture

A Java modular monolith with Gradle multi-project boundaries. Introduce modules as features warrant them. Split each layer by content family where independent ownership helps.

| Boundary | Input → output | Invariant |
|---|---|---|
| Application | CLI or desktop request → run result | One service coordinates progress, cancellation and output |
| Bedrock frontend | Pack set → source model | Preserve versions, paths, unknown fields and identifiers |
| Analysis | Source model → versioned IR | Resolve references and units, retain provenance |
| Compatibility | IR + target + options → capability decisions | Explain unsupported components and approximations |
| Planning | Decisions + dependency graph → conversion plan | Account for missing items, collisions and dependent recipes |
| Backend | Plan → Java sources, resources and metadata | Keep Fabric details behind backend API |
| Build | Trusted project → artifacts | Pin toolchain, support cache replay and record failures |
| Validation | Artifacts → evidence | Distinguish structural, compile, runtime and manual evidence |
| Reporting | Diagnostics + evidence → JSON, HTML and logs | Preserve element, component and property details |

Use typed, preferably immutable IR values and internal providers for readers, translators, generators and validators. Keep IR independent of Minecraft, Fabric, NeoForge, GeckoLib and CLI classes. Keep common runtime free of client imports. Reject module cycles. Separate visual code from authoritative server behavior and synchronize state explicitly.

Prefer native resources or semantic mappings. Add library adapters when validated and minimal runtime modules for unmet needs. Track shared versus embedded dependencies and collisions across independently converted mods. Strict mode must expose loss. Permissive mode may use documented approximations. Freeze exact fallback rules in versioned contracts before affected work.

Example: a recipe depends on an unsupported item. Preserve both source locations, classify the item, propagate the missing dependency to the recipe and explain any omission. Never emit a dangling recipe silently.

## Reproducibility

Record input digest, configuration, target, pinned dependency set, template and converter versions. Order providers and resources deterministically. Exclude machine paths, timestamps and random IDs from generated source. Compare source trees and attempt binary hash equality across repeat builds.
