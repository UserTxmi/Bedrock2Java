# Verification plan

Apply each category where relevant. Mark omissions and unavailable environments explicitly.

| ID | Check |
|---|---|
| T01 | Unit behavior and negative cases |
| T02 | Contract fixtures shared before parallel work |
| T03 | Integrated module interactions |
| T04 | Minimized regression case for each reproducible defect |
| T05 | End-to-end input through installed output |
| T06 | Approved golden files with reviewed changes |
| T07 | Input property and invariant tests |
| T08 | Invalid inputs, limits and isolation |
| T09 | Compile generated projects |
| T10 | Server GameTests |
| T11 | Client GameTests |
| T12 | Dedicated server connection and synchronization |
| T13 | Performance, memory and stability |
| T14 | Director's manual acceptance |

Preserve failing examples before fixes. Record observed failure, corrected outcome and regression evidence. Keep original synthetic and authorized public cases with expected properties, commands, attribution and limitations. Run private cases outside tracked paths and public CI.

Provisional line coverage goals for calibration in TECH-01 are 95% for compatibility, 90% for domain, readers, analysis and planning, 85% for generators and 75% for external adapters and CLI. Inspect branches and missing edge cases. UI target pending.

Measure reading, analysis, planning, generation and compilation separately. Record input size and count, cold/warm caches, peak memory, output bytes, server start time, FPS and MSPT as applicable. Record unavailable values explicitly.

For a playable candidate give the director exact prerequisites, supported game version, test add-on, identifiers, installation steps and expected behavior. Test the same content in singleplayer and on a dedicated server, reconnect and check persistence. Record hashes and observed results. A compile result alone is insufficient.
