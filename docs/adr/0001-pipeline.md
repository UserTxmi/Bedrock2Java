# ADR 0001 · Hybrid conversion pipeline

Accepted · D17–D19, D25–D27, D31–D38.

Direct Bedrock-to-Fabric generation would mix source parsing with target semantics. A universal runtime would add overhead to simple packs. Adopt a Java modular monolith with explicit source, IR and plan boundaries, native emission where practical and optional adapters or runtime components.

Consequences include extra model transformations and contract maintenance. Use fixtures at each boundary for independent DOT work. Revisit when evidence from TECH-01 or a new target exposes a concrete limitation. Record supersession in a new ADR.
