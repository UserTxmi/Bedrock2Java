# TASKS · E02-A

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| A1 | Dispatch inspect through injected command and trusted services only | Base | app/ | R3 | CLI | Exact options, usage, cancel, missing/duplicate services, Fault codes, no conversion backend; unchanged convert dispatch. Stop on backend access. |
| A2 | Anchor selected directory or archive file, snapshot safely with joint budget | Base | host/ | R4 | Host | Prove identity under races, links, mounts, overlap, two limits at N and N+1, cancellation and unsupported refusal. Stop on stale or out-of-root access. |
| A3 | Validate ZIP, MCPACK and MCADDON → I-AB | A2 | host/ | R4 | Archives | Metadata preflight, signed descriptors, nested aggregate counts, invalid names, link flags, CRC, canonical and local conflicts. Assert no callback or extraction on rejection. Stop on unbounded read. |
| A4 | Verify I-BC receipt and I-CA bundle, publish without replacement | A1,A3 | app/, host/ | R4 | Assembly | Directory, ZIP, nested and individual pack calls. Reject mutated inventory, status, HTML and late interruption. Preserve previous contents and race two writers. Stop on partial output. |
