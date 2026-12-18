# C2 evidence

**2026-12-18 UTC, Linux x86_64 cloud** · frozen base `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`.
The assigned C ref and target ref both matched it at preflight; all 27 SHA256SUMS entries verified before implementation. Isolated task branch and worktree; no sibling inputs. Build/run: Eclipse Temurin 25.0.5.1+2 (full JDK). Only synthetic expected payloads and private scratch output. All D108 states below describe the named observation only.

| Criterion | D108 | Observed evidence |
|---|---|---|
| Standalone Java CLI packaging | PASS | SHA-256 `a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8`, 746,782 bytes, actual `java -jar` invocation produced editable projects. |
| Repackaging byte identity | PASS | Two isolated javac/class packaging runs from the same sources and pinned inputs yielded that same SHA-256; `cmp` returned 0. |
| Protocol input conformance for Ruby | PASS | Generated independently from the frozen Ruby expected payload, not B. PNG `5e2e3182c6a049dd4757e2ec6e5c7855ad9d59183c348e330e15088c8e1430aa`. |
| Protocol input conformance for Azure | PASS | Generated independently from frozen Azure. PNG `93478d8f5eb117bdf25ddc0d132b6c6f098e1a72b80d3444a13fcf8575ce7b3c`. |
| Inspected generated source/asset manifest for Ruby | PASS | SHA-256 `750a8e676e085d8779cb1c64712678dddc8fe4bc40f1b21262cf9706b06f0b2c`. |
| Inspected generated source/asset manifest for Azure | PASS | SHA-256 `aa67222b84fc7dce0313617e65a8b490fc673f0cb645c71ce8cde32088c1e30f`. |
| Single-host emission measurements | PASS | At 21:53:26 UTC, new JVM processes issued success for both cases. Ruby: 2 input files/320 B, 19 output files/78,057 B, 0.196 s elapsed, 62,712 KiB peak RSS. Azure: 2/321 B, 19/78,063 B, 0.133 s, 63,424 KiB. Warm filesystem effects possible; not build time, a quota, or a performance target. |
| Display/JVM game/client/server behavior | UNTESTED in C2 | Emission never starts the game. See C4–C5 for separate compilation/registration/runtime evidence. |
| Windows emitter execution | UNTESTED | Linux is the tested host; platforms were not substituted. |

Manifest digest algorithm: visit regular files below `src/` ordered by relative path; incrementally hash UTF-8 project-relative path, NUL, and raw 32-byte SHA-256 of each file. Byte comparison across repeated roots additionally covers **all** 19 files (including reports and wrappers). No `build/` or Gradle cache enters any comparison.

### Black-box checks

Each row below denotes a separately executed observable criterion; the command is `python3 tests/EmitterTest.py EMITTER_JAR FROZEN_CASES`. Failure criteria for invalid payloads: nonzero status, `EMIT-INPUT:` on stderr and no output directory. Source assertions inspect generated source; they do not run Minecraft. Total **59 PASS**.

| Criterion | D108 |
|---|---|
| `ruby/cli` | PASS |
| `ruby/item-definition` | PASS |
| `ruby/model` | PASS |
| `ruby/png-integrity` | PASS |
| `ruby/translation` | PASS |
| `ruby/mod-metadata` | PASS |
| `ruby/registration-source` | PASS |
| `ruby/honest-evidence` | PASS |
| `ruby/editable-wrapper` | PASS |
| `ruby/all-project-bytes-repeat` | PASS |
| `azure/cli` | PASS |
| `azure/item-definition` | PASS |
| `azure/model` | PASS |
| `azure/png-integrity` | PASS |
| `azure/translation` | PASS |
| `azure/mod-metadata` | PASS |
| `azure/registration-source` | PASS |
| `azure/honest-evidence` | PASS |
| `azure/editable-wrapper` | PASS |
| `azure/all-project-bytes-repeat` | PASS |
| `mutated/cli` | PASS |
| `mutated/item-definition` | PASS |
| `mutated/model` | PASS |
| `mutated/png-integrity` | PASS |
| `mutated/translation` | PASS |
| `mutated/mod-metadata` | PASS |
| `mutated/registration-source` | PASS |
| `mutated/honest-evidence` | PASS |
| `mutated/editable-wrapper` | PASS |
| `unknown-schema/rejected-before-writing` | PASS |
| `boolean-schema/rejected-before-writing` | PASS |
| `uppercase-id/rejected-before-writing` | PASS |
| `relative-id/rejected-before-writing` | PASS |
| `absolute-id/rejected-before-writing` | PASS |
| `nonportable-id/rejected-before-writing` | PASS |
| `wrong-icon-path/rejected-before-writing` | PASS |
| `absolute-icon/rejected-before-writing` | PASS |
| `decimal-stack/rejected-before-writing` | PASS |
| `high-stack/rejected-before-writing` | PASS |
| `zero-stack/rejected-before-writing` | PASS |
| `string-stack/rejected-before-writing` | PASS |
| `hash-mismatch/rejected-before-writing` | PASS |
| `uppercase-digest/rejected-before-writing` | PASS |
| `empty-name/rejected-before-writing` | PASS |
| `unexpected-key/rejected-before-writing` | PASS |
| `duplicate-key/rejected-before-writing` | PASS |
| `malformed-json/rejected-before-writing` | PASS |
| `trailing-json/rejected-before-writing` | PASS |
| `non-utf8/rejected-before-writing` | PASS |
| `too-big-json/rejected-before-writing` | PASS |
| `missing-field/rejected-before-writing` | PASS |
| `unexpected-entry/rejected-before-writing` | PASS |
| `wrong-image-format-with-matching-hash/rejected-before-writing` | PASS |
| `linked-input/rejected-before-writing` | PASS |
| `linked-output-parent` | PASS |
| `existing-output-preserved` | PASS |
| `no-input-overlap` | PASS |
| `missing-has-no-emittable-payload` | PASS |
| `usage-status` | PASS |

### TECH-11 parser contrast

Run the independent test-only comparison as documented in README. Both strict streaming implementations classified each sample as specified; no external schema engine is claimed.

| Schema sample | Jackson Core 2.23.1 | Gson 2.13.2 |
|---|---|---|
| valid – accept | PASS | PASS |
| unknown version – reject | PASS | PASS |
| duplicate key – reject | PASS | PASS |
| fraction – reject | PASS | PASS |
| malformed JSON – reject | PASS | PASS |
| trailing document – reject | PASS | PASS |
| numeric string – reject | PASS | PASS |
