# TASKS

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| E01-C1 | Validate typed plan and emit fixed-target project | Base | fabric/ | R3 | Generator | Golden and changed plans, ID, namespace, escaped literals, stack, paths, icon hash, deterministic resources, no client imports. Stop before writes on malformed data. |
| E01-C2 | Build isolated trusted control with pinned tools | Base | build-adapter/ | R4 | Builder | Cold/warm/offline, missing cache, timeout, cancellation, child cleanup, credential isolation, measurements. Stop if unsafe or Loom unavailable. |
| E01-C3 | Inspect production JAR and inventory | Base | build-adapter/ | R3 | Inspector | Generated synthetic archive controls for missing/duplicate entries, dev JAR, wrong class, ID, icon, size limits or external paths. No success on mismatch. |
| E01-C4 | Assemble Backend provider, build from golden plans and inspect | C1,C2,C3 | fabric/, build-adapter/ | R4 | Assembly | Actual receipts, clean paths, repeat hashes, malformed plan rejected before writes, source vs binary evidence. Never replace Loom evidence with javac or mocks. |
