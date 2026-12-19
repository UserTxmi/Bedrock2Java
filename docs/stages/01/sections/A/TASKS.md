# TASKS

| ID | Goal | Dependencies | Paths | Risk | Worker | Expected evidence |
|---|---|---|---|---|---|---|
| E01-A1 | CLI defaults, help, orchestration, cancellation and provider injection | Base | app/ | R3 | CLI | Exit and call counts for success, rejection, invalid options, unavailable provider, interrupted build. Stop on false success. |
| E01-A2 | Host capability gate, bounded snapshot, private staging, no-clobber publisher | Base | host/ | R4 | Host | OS probes, links, reparse points, special files, aliases, path replacement, two writers, budget and overlap tests. Stop before access if not contained. |
| E01-A3 | Spanish JSON/HTML/log and console projection | A1 | app/ | R3 | Reports | Compare fields, escaping, privacy, loss and evidence for Ready, Rejected and Failed. Stop on active markup or omitted loss. |
| E01-A4 | Assemble Application provider, launchers, distribution recipe and receipt checks | A2,A3 | app/, host/ | R4 | Assembly | Private clean install away from source with test-only providers. Reject wrong digest, truncated receipts, unexpected files, late failure, output races; preserve prior tree. No binary commits. |
