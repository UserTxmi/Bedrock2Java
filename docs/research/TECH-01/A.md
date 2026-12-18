# DOT 01 · A · Cloud, build and publication

Own only experiments/tech-01/a/. Use AGENTS.md, README.md and CONTRACTS.md. No other section's outputs are prerequisites.

| Task | Depends on | Deliverable and evidence |
|---|---|---|
| A1 | — | Validate the candidate coordinates and official sources. Provision a scoped full JDK 25 and verified Gradle wrapper. Record java, javac, jar and a successful --release 25 compilation. |
| A2 | — | Verify multi-file connector transport in a disposable task branch restricted to A. Include text and a synthetic PNG. Test add, update and remove of only that disposable copy. Compare Git trees, raw bytes, expected parent and fresh checkout. No force push. |
| A3 | — | Design cold/warm measurement and session recovery. Record available storage and actual limits. Recover a harmless local marker from a new session if available and test remote recovery separately. |
| A4 | A1 | Build a two-module Java smoke project with a real external dependency and a JUnit test. Verify actual artifacts. Record cold, warm and offline builds from clean output using the prepared cache. |
| A5 | A3, A4 | Supply Linux and Windows commands, timings, memory evidence and cache inventory. Provide a CI proposal under A only if a runner is needed. Mark unexecuted OS tests UNTESTED. |
| A6 | A2, A5 | Independently review publication and supply-chain checks. Submit report, scripts, manifests, limitations and draft PR. |

A2 may use the approved connector route. If scoped branch creation or binary transfer fails, preserve local evidence and report the fallback. Do not commit credentials, JDK archives, actual game assets or caches. Keep the initial example small and record tested byte counts. A small write cannot demonstrate unrestricted scale.
