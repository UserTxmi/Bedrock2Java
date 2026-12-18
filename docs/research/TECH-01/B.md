# DOT 02 · B · Bedrock input and transformation

Own only experiments/tech-01/b/. Use AGENTS.md, README.md and CONTRACTS.md. Work entirely from shared cases. Bootstrap locally as needed.

| Task | Depends on | Deliverable and evidence |
|---|---|---|
| B1 | — | Inspect prior reader and planner. Select pinned Java JSON tooling after checking duplicate keys, type handling and diagnostics. Supply an isolated CLI build. |
| B2 | — | Design typed source, IR and conversion plan for one item. Include provenance and error mapping. Test from in-memory synthetic values. |
| B3 | — | Write black-box tests against the three vectors including the missing PNG. Add manifest mismatch, traversal and invalid stack negatives in temporary copies. |
| B4 | B1, B2 | Implement scoped manifest, item and atlas parsing. Resolve references deterministically. Implement the CLI, atomic payload output and diagnostic contract. |
| B5 | B2 | Evaluate Palantir JavaPoet with a small generated descriptor, string escaping and compile check. Record exact dependency and license. |
| B6 | B3, B4, B5 | Run goldens and a fresh unseen property edit with expected/ inaccessible to the converter. Review input isolation independently. Submit report and draft PR. |

Never read C's implementation or assume A's installation. Owning the Bedrock reader does not imply starting the product codebase.
