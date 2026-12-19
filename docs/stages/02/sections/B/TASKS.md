# TASKS · E02-B

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| B1 | Validate View, locate pack roots and preserve virtual provenance | Base | bedrock/ | R3 | Discovery | Four layouts, loose BP/RP, arbitrary wrappers, duplicates, no manifest, unowned files, nested roots, bounds before cloning. Stop on silent filtering. |
| B2 | Strict bounded manifest reader and shared internal JSON parser | Base | bedrock/ | R3 | Manifest | v2, duplicates, token caps, wrong types, invalid UTF-8, dependency order, module vs header, external requirements, unknown version rejected. Stop on coercion. |
| B3 | Family classification and definition index from typed samples | Base | analysis/ | R3 | Inventory | Two geometries in one file, separate server/client identifiers, OTHER, functions and scripts inert, byte hashes and pointers. Use prepared decoded inputs for isolation. Stop on invented semantics. |
| B4 | Assemble Reader, thread budgets, preserve conversion | B1,B2,B3 | analysis/, bedrock/ | R3 | Assembly | Actual I-BC on shared Views, changed RP version, repeated and conflicting identities, adversarial budgets, stable order and regression. Stop on disk access or fabricated projection. |
