# C-R1.1 · Independent emitter contract vectors (Linux)

Scope: file-interface conformance of the installed `java -jar emitter.jar PAYLOAD PROJECT`. No sibling delivery,
converter, game files, Gradle build or runtime launcher was used. P01: reuse the reviewed CLI, pinned C1 template,
C2 packaging, frozen golden payloads and [59-check baseline](RESULTS.md); add independent, black-box boundary
vectors rather than changing the generator. Only the test and this evidence were added by the C-R1.1 author.

## Provenance and run ledger

All times are 2026-12-18 UTC; Linux x86_64, Debian 13, kernel 6.18.64, Python 3.12.16,
Eclipse Temurin 25.0.5.1+2-LTS (`javac 25.0.5.1`). Fresh isolated worktree at the previous C head;
the frozen common base remains `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`. No binary is committed.

| Series | Revision / tree and measured evidence | D108 |
|---|---|---|
| Original Linux regression and packaging, 23:13:40–23:13:48 | C head `47cc5bb7eb7f7be30f9786b14bab35ccc2ad3883`, tree `5c2bbfab1bf902fceef8fa47e55290ef6729fd9b`. Rebuilt the standalone JAR, then executed unchanged `tests/EmitterTest.py`; every one of the 59 criteria [listed individually](RESULTS.md#black-box-checks) passed again. Log digest `3e7bdb356c71b9fc1b710e2785364b781bda34174ab0e04e27d8193fa286f42a`. | PASS |
| R1 conformance, 23:14:39–23:14:45 | New test at author revision `e484b1887804475c853af016bb21066d82be77e9`, tree `84b90f794e9803a985aa8f188dc323f29d1d0d1f`; its only delta from previous C is `emitter/tests/R1ProfileTest.py`. All 40 individual observations below passed. Log digest `e74ca8b49f56e25b12d3b23ec32676904a3827c5144a851cf2157618e46d0c24`. | PASS |
| Golden sources and resources, 23:15:13–23:15:14 | Fresh Ruby/Azure emissions from that same executable and the original golden inputs. Their six `src/` file manifests (algorithm in RESULTS.md) match the historical digests: Ruby `750a8e676e085d8779cb1c64712678dddc8fe4bc40f1b21262cf9706b06f0b2c`; Azure `aa67222b84fc7dce0313617e65a8b490fc673f0cb645c71ce8cde32088c1e30f`. Each report still says GENERATED. | PASS |
| Frozen inputs / integrity | The 27 entries in the frozen `SHA256SUMS` were checked before editing and again after the R1 suite; all matched. The suite also snapshots its own copies before and after each invocation. | PASS |

The isolated bootstrap verified the original JDK archive SHA-256
`760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`.
Actual rebuilt `emitter.jar`: **`a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8`**,
byte-identical to the previous C artifact. Packaging verified the original JavaPoet/Jackson pins and the nine pinned
template files. Historical suite SHA-256: `adb5887061f4948419633e9f91197beae162e29c847403b0f424b36bbd753543`;
R1 suite SHA-256: `0778427614b83384462987a12d685f111f0edce35eae471c6702dc365a755562`.

## What a PASS means for each row

- **Accept:** exit zero with empty stderr; exactly one new project next to the unchanged input copy. Check
  ID and stack in common Java source; item/model references; exact translation; original PNG bytes; and exact
  report facts (evidence **only GENERATED**). Repeat with another new input copy and another new project in a
  different clean root; compare the entire output tree (relative path, file/directory type, mode and file bytes).
- **Reject:** nonzero exit, stderr begins with `EMIT-INPUT:`, no project or other destination-side residue; the input
  tree's types, modes and bytes remain unchanged. Rejections are successful *tests*, not successful emissions.
- **Preserve:** valid input against an existing destination yields nonzero / `EMIT-OUTPUT:` and unchanged types,
  modes and bytes for the entire input and destination tree.
- Inputs are independent copies of Ruby except the separate Azure control and the deliberately absent Missing
  path. Static PNG vectors are constructed locally with IHDR, valid IDAT, IEND, correct lengths and CRCs and a
  recomputed lowercase SHA-256. The byte-size pair uses a valid ancillary tEXt chunk. The 8192/8193 JSON
  documents contain the same valid six fields with trailing JSON whitespace, verified at their serialized sizes.
  Supplementary and isolated-surrogate vectors are represented as JSON escapes to exercise the decoded Java value.

| Criterion (actual test label) | Expected behavior | D108 |
|---|---|---|
| ruby-16 | Accept, stack 16 | PASS |
| azure-8 | Accept, stack 8 | PASS |
| mutation-5 | Accept, stack 5 | PASS |
| stack-1 | Accept, stack 1 | PASS |
| stack-64 | Accept, stack 64 | PASS |
| stack-0 | Reject | PASS |
| stack-65 | Reject | PASS |
| name-256-letters | Accept, 256 letters | PASS |
| name-256-including-supplementary | Accept, 255 letters plus one supplementary point | PASS |
| name-257 | Reject | PASS |
| name-embedded-format | Reject embedded U+200D | PASS |
| name-no-silent-normalization | Accept with spaces and decomposed accent intact | PASS |
| name-blank | Reject Java-blank name | PASS |
| name-iso-control | Reject embedded U+0085 | PASS |
| name-lone-high-surrogate | Reject | PASS |
| name-lone-low-surrogate | Reject | PASS |
| id-160 | Accept, 59 + colon + 100 | PASS |
| id-161 | Reject, 60 + colon + 100 | PASS |
| id-101-segment | Reject 101-character path with namespace x | PASS |
| id-100-namespace | Accept, namespace length 100 and short path | PASS |
| id-101-namespace | Reject namespace length 101 independently of total bound | PASS |
| id-con-aux | Reject con:aux | PASS |
| id-reserved-extension | Reject x:aux.txt | PASS |
| id-trailing-dot | Reject x:fin. | PASS |
| id-empty-segment | Reject x:a//b | PASS |
| id-dot-segment | Reject x:a/./b | PASS |
| id-parent-segment | Reject x:a/../b | PASS |
| id-nested-reserved | Reject x:parts/lpt9.cfg | PASS |
| id-nested-valid | Accept conifer:herb/tea.leaf without renaming | PASS |
| png-256x256 | Accept | PASS |
| png-257x256 | Reject, excessive width only | PASS |
| png-256x257 | Reject, excessive height only | PASS |
| png-one-mib | Accept, valid 1×1 static file exactly 1,048,576 bytes | PASS |
| png-over-one-mib | Reject, valid file of 1,048,577 bytes | PASS |
| json-8192-valid | Accept | PASS |
| json-8193-valid | Reject | PASS |
| preserve-existing-file | Preserve ordinary file | PASS |
| preserve-existing-empty-directory | Preserve empty directory | PASS |
| preserve-existing-directory | Preserve populated directory with nested sentinel | PASS |
| missing-no-payload | No frozen Missing payload exists. Passing its absent path yields nonzero / EMIT-INPUT, no output and no TEXTURE-001 from C. | PASS |

The safe C acceptance profile need not be identical to a converter's parser; these experiments neither test
the converter's chunk policy nor assert any B output. Fourteen positives each ran twice; 22 input negatives,
three existing destinations, and the separate absent-input check ran once. No observed R1 vector required a
production change. Alternate compilation, registry tests, Loom and gameplay are **not** reclassified on the basis
of these runs. Historical binary/registry results are not new R1 runs.

## Reproduction (from the repository root)

Use a new private directory outside the checkout. With the verified JDK already available, skip provisioning and
supply its `JAVA_HOME`. The first packaging step needs the two verified library JARs in its cache or network access
to their pinned URLs. The R1 suite does not start Gradle, Minecraft, a client, a server, or CI.

```sh
set -eu
OUT="$(mktemp -d)"
C="$PWD/experiments/tech-01/c"
CASES="$PWD/docs/research/TECH-01/shared/cases"
( cd docs/research/TECH-01 && sha256sum -c SHA256SUMS )
"$C/tools/bootstrap-linux.sh" "$OUT/platform"
export JAVA_HOME="$OUT/platform/jdk" EMITTER_DEP_CACHE="$OUT/emitter-deps"
export PATH="$JAVA_HOME/bin:$PATH"
sh "$C/emitter/build.sh" "$C/control" "$OUT/emitter.jar"
sha256sum "$OUT/emitter.jar"
python3 -B "$C/emitter/tests/EmitterTest.py" "$OUT/emitter.jar" "$CASES" > "$OUT/original59.log"
python3 -B "$C/emitter/tests/R1ProfileTest.py" "$OUT/emitter.jar" "$CASES" > "$OUT/r1.log"
sha256sum "$OUT/original59.log" "$OUT/r1.log"
( cd docs/research/TECH-01 && sha256sum -c SHA256SUMS )
```

See [historical C2 results](RESULTS.md) and [section results](../README.md) for different evidence levels.
