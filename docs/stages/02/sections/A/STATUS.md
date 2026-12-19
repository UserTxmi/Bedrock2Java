# E02-A · section status

Frozen base `e00c435e4c8c9ac47fd0d2ef1002af607599a1b4`, base tree `c176b7978f2f1cbd2acf674ad26dc804fc3365d1`. Only the existing `section/02-a` is used; target `stage/02`, draft, no merge. Tree IDs identify precisely the tested code even though a commit cannot embed its own hash.

| Task | State | Tested code tree | Direct evidence | UTC, 2026-12-19 |
|---|---|---|---|---|
| A1: command and trusted dispatch | VERIFIED | app `b6a2d422a03bc7c0331c56250602702fa3a3e370` | 4 focused command tests; installed SPI discovery, arguments and cancellation | 21:35:00 initial, 21:43:53 final |
| A2: anchored capture | VERIFIED | host `64ddb934deb71719dcff7b1435f2f07ea2cb030e` | Fixed descriptors, type, mount and source identities; size, deadline and preservation controls | 21:35:27 initial, 21:44:07 independent |
| A3: archive view | VERIFIED | same host | Raw metadata preflight, bounded Commons reader, CRC, joint ledger and six synthetic layout variants | 21:35:27 initial, 21:44:07 independent |
| A4: receipt and publication | VERIFIED | same app and host | Real Command with injected Reader/Reporter; strict JSON/escaped log, both exit paths, late interruption, two processes and independent installation | 21:43:03–21:44:07 |

[Direction report](REPORT.md) · [Criterion-level evidence](CHECKS.tsv) · [Reproduction](VERIFY.md) · [Remaining limits](BLOCKERS.md). This is section evidence, not stage acceptance.
