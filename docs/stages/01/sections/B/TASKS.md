# TASKS

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| E01-B1 | Parse bounded JSON, manifests and item into source model with locations | Base | bedrock/ | R3 | Reader | Exact UUID/version pairing, type and encoding tests, duplicate keys, ambiguity, limits and unsupported input. Stop on silent normalization. |
| E01-B2 | Source examples → typed IR → compatibility → plan | Base | analysis/ | R3 | Planner | Stack 1/64 vs 0/65, booleans, decimals, canonical identity, both glint modes, provenance and unknowns. Stop on loss without finding. |
| E01-B3 | Resolve atlas and validate static PNG without mutation | Base | bedrock/ | R3 | Assets | Missing, malformed, CRC, trailing data, decompression caps, alias and wrong texture key; exact bytes on success. Stop on unbounded reads. |
| E01-B4 | Assemble Analyzer provider and regression suite | B1,B2,B3 | analysis/, bedrock/ | R3 | Assembly | Golden plans and Missing, change ID/name/icon/stack and filename independently, prove no access to expected data or host in production. Stop if rejection can yield plan. |
