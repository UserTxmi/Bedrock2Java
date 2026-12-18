# DOT 03 · C · Fabric project and game verification

Own only experiments/tech-01/c/. Use AGENTS.md, README.md and CONTRACTS.md. Bootstrap independently using the official example and expected payloads.

| Task | Depends on | Deliverable and evidence |
|---|---|---|
| C1 | — | Verify the target, replace the example snapshot and prepare a pinned standalone Fabric project. Resolve real artifacts and build a control JAR. |
| C2 | — | Implement validated input handling and source/resource emission from the two golden payloads. Test invalid schema, identifier, PNG hash and path rejection. |
| C3 | — | Specify real client, dedicated server, reconnection and GameTest checks with separate evidence levels. Inspect runner display support and prepare a fallback runbook. |
| C4 | C1, C2 | Package emitter.jar. Generate both projects, compile them independently and inspect production JAR paths, metadata, resource hashes and server-safe entrypoint. |
| C5 | C3, C4 | Run available tests. Start a dedicated server only in a suitable authorized environment with license terms already handled by the owner. Verify item registration and stack behavior. Record client and connection checks separately. |
| C6 | C5 | Independently review code generation and configuration isolation. Provide execution evidence, blocked steps, reproducible commands and draft PR. |

Do not accept agreements, publish a server, embed private inputs, bundle Minecraft or use another section's code. A loopback check or a successful build does not demonstrate a playable client. Generated game outputs stay outside tracked files.
