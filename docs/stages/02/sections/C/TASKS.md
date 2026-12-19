# TASKS · E02-C

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| C1 | Validate I-BC, resolve declared graph | Base | inspection-report/ | R3 | Graph | Reject bad schema and invalid module/header identity. Exercise cycles, exact/absent/version/ambiguous/external, separated packs. Stop on arbitrary winner. |
| C2 | Spanish diagnostic projection and counts from expected edges | Base | inspection-report/ | R3 | Diagnostics | Ordered issue locations, cause and remedy, two definitions per one model, unknown coverage, no conversion claims. Stop on inferred external absence. |
| C3 | Bound and serialize JSON, log, static HTML from golden Report | Base | inspection-report/ | R4 | Rendering | Round-trip exact values, hostile literal names, escaped markup, output limits, no exfiltration or I/O. Stop on active content or inconsistent views. |
| C4 | Assemble Reporter and run boundary and mutation suite | C1,C2,C3 | inspection-report/ | R3/R4 | Assembly | Real bundles for all shared inventories, changed ids and versions, interruption, bounded resource use, stable hashes. Stop on output misalignment. |
