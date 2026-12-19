# E02-C · declared dependencies and Spanish reports

**Result:** the installed in-memory Reporter passed the section checks on Linux x64. It does not read packs, execute content, fetch dependencies, publish files or determine convertibility. [Draft PR #19](https://github.com/UserTxmi/Bedrock2Java/pull/19) is section work only.

## Provenance and scope

Frozen base `e00c435e4c8c9ac47fd0d2ef1002af607599a1b4`, tree `c176b7978f2f1cbd2acf674ad26dc804fc3365d1`. At preflight (21:33 UTC), the existing section and stage refs both pointed to this commit; the authenticated repository actor had push access; no existing section PR, section changes or workflow specification at the tip. Origin and both remote refs were checked again before publication. Only `section/02-c` was advanced, with an expected old SHA and no force. The branch was not recreated. Shared contracts and fixtures were read-only. No sibling implementation, private add-on input, CI action or published binary was used. No shared files or sibling branches were changed.

| Remote evidence | Commit | Tree |
|---|---|---|
| First C1–C3 checkpoint (13 scoped source/test files), draft opened 21:37:40Z | `ec9345af7f2ae711438dc03a4f227a760d866c3c` | `e142d63a2d57e33cec3278e962dff204757bfb84` |
| Exact complete production and test content | `51ef086c955fa7c8cfbea414f9aa47b7eed3488a` | `3c0693ff3cde86529c5242f58dd047ff38d76b68` |
| Module subtree for both final test runs and handoff | `inspection-report/` | `a349eb265c668fd33ba69c164d25244a4dcfc32e` |

The final PR ref also includes this evidence; its HEAD/tree are reported outside this file to avoid a self-referential commit ID.

## What the user receives

The public, no-argument service `Inspection$Reporter` returns an unchanged immutable Inventory, a Report and three strings. One method-scoped, monotonic 30-second budget covers validation, diagnostics, JSON, log and HTML. Cancellation takes precedence. There is no partial successful bundle when a bound is exceeded.

* **C1:** portable path, layout, marker/alias, file/directory identity, root ownership, order, UUID/version/module selectors, family/pointer observations and all visible size limits are rechecked before diagnostics. Only header UUIDs are indexed. Ambiguous candidates are *all* retained in sorted order, regardless of version. Duplicate module IDs across *different* packs are permitted.
* **C2:** project one issue per bad edge, then one for each duplicate header, then at most one for disconnected components, using all candidate pairs ignoring direction. External module availability is not tested. The Spanish log gives declaring pack, selector/version, source and pointer, actual candidates/versions, cause and action. It uses no invented label for a missing pack. Reports separate observed files from definition count; OTHER is visible.
* **C3/C4:** serialize the Report records with explicit nulls; show semantic markers and every observation in Spanish. Encode only the text node between two fixed HTML literals. Output cannot add variable markup or attributes. Bound each UTF-8 file including its final LF to 8 MiB; cap on *escaped* HTML is separate. No profile, platform path, environment value, timestamp, raw source content or exception is added by the Reporter. Provenance paths in reports are validated virtual inventory paths.

## P01 and non-author reviews

1. [Microsoft's manifest reference](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/addonsreference/packmanifest?view=minecraft-bedrock-stable) distinguishes header UUID/version from `module_name`. Use this for declaration semantics only; no engine load-order or API-availability claim. [Pinned legacy MIT summary](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/inspect_summary.py), blob `2dc330e963bc8d5d7f7baa5b8fc1cb7e5a22d2e8`: adapt counting and the inventory-not-playability distinction. Reject time-varying fields, top-N truncation and conversion percentages. No Python app code or sample content reused.
2. Reuse already-locked [Jackson](https://github.com/FasterXML/jackson-databind) writer for records, not a hand-rolled JSON grammar or a template engine. Core/databind 2.23.1, annotations 2.23; three existing development JARs total 2,411,956 bytes. All contain Apache-2.0 LICENSE and NOTICE (common LICENSE SHA-256 `cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30`); keep embedded attributions when packaging is separately authorized. No new module/runtime dependency, artifact or service charge. Fixed text-node rendering needs no HTML engine. Reopen selection on DTO, pin, license or upstream security changes; not a blanket security certification.
3. Three direct workers, no recursive delegation. Launch parameters `gpt-6.2-astra` / `max` for Graph/Assembly (21:32:29Z), Diagnostics (21:32:46Z), Rendering (21:32:59Z). Orchestration observed all three running after 21:32:59Z. These are configuration and overlap evidence, not attestation of provider internals. Three isolated task branches/worktrees; one section writer. C1–C3 began after independent readings; C4 started only after all three were available. No merge across sections.
4. **Preimplementation R3:** Diagnostics and Rendering checked `inspect/v1`, frozen DTOs, Samples/ExchangeTest and sections. Graph identity is header-based; all ambiguous/version candidates connect groups; text, JSON and static HTML must retain exact semantic/provenance values. Identified no shared-contract contradiction. The production boundary was designed around those distinctions.
5. **Post R3 / reinforced C4 review (Rendering, not author of C1/C2/C4):** reviewed virtual ownership, nulls/limits, selectors, ordering, independence, traces, no I/O, one Budget and unique public provider. Added an independent scan/closure oracle over 96 seeded graphs through ServiceLoader, including all five resolutions. Targeted selection 16/16, 21:38:30.863–21:38:36.884Z, log SHA-256 `db8ca13395b7379a7b2c5bec15577cbf11afe76d87abbd67f2dc88ef557d95cd`.
6. **Reinforced R4 (Diagnostics, not author of renderer/assembly):** verified fixed HTML, exact JSON/visible trace, UTF-8 accounting, all-candidate projections, concurrent reuse, cancellation during JSON serialization, correct no-return on oversize escaped HTML. Added independent port tests (two real-port tests and one internal cancellation seam). 3/3, 21:39:11.884–21:39:12.836Z, SHA-256 `776d442eeb68c82440780a948ee90b93bed50fa969a9c0e6d4877dcd36049677`. No unresolved finding. Production was unchanged after these reviews.

## Toolchain and replay

Authorized managed Linux 6.18.64 x86-64 cloud, non-root, private tmpfs workspace (4.9 GiB volume; over 4 GiB free during the checks), 9 visible processors, approximately 9.7 GiB host RAM. No user machine, game installation or personal profile. Private JDK: Temurin 25.0.5.1+2 (archive SHA-256 `760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`); Gradle 9.8.2 distribution `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`, wrapper JAR `3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`. Each was checked before execution. Locks: e01 `afcb9619fd4929f0316ceb7eea18621efde3697160dfba4e8648e5b571926e90`, inspect `9f9aa8af1951931d1d97f123f713d3c1d882ecd097e6a81c9c6a7f5b24038c4a`. Connected provisioning fetched development tools only; reused verified private cache thereafter. See [TOOLS](../../TOOLS.md) for pinned sources.

Run from a clean checkout. First reproduce the infrastructure check **on the frozen base**; the base has no Reporter. Use the same verified JDK, wrapper distribution and private Gradle cache on the section head. Do not run provider test classes while Gradle is recompiling them.

```sh
export JAVA_HOME=/path/to/verified/private/jdk25 PATH="/path/to/verified/private/jdk25/bin:$PATH"
export GRADLE_USER_HOME="$(mktemp -d)"
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon --version
python3 gradle/bootstrap.py --offline
./gradlew --offline --no-daemon -Psection=C :inspection-report:inspectBase
# At section head, with the verified tool cache and wrapper:
./gradlew --offline --no-daemon -Psection=C -Pdelivery=true check
./gradlew --offline --no-daemon -Psection=C -Pdelivery=true --rerun-tasks check
```

| Step (UTC on 2026-12-19) | D108 | Observed |
|---|---|---|
| Connected bootstrap ended 21:34:56; offline recheck ended 21:35:28 | PASS | 11 pins verified twice; identical stdout SHA-256 `b6976e1531192228842f91d17618b1da357b8ff95c21e90333546b8f4adb6576`. |
| HostProbe / Gradle version, 21:35:28 | PASS | Linux SecureDirectoryStream present, exact JDK and Gradle. Not a filesystem publisher test. |
| Frozen `:inspection-report:inspectBase` through 21:35:35 | PASS | 7 passed / 1 deliberately skipped live-delivery case / 0 failures. Log `8b36407960ad15c9f7ff38d803d27b03b715a741607ae4d29e58c914329568e7`. No product provider on base. |
| C1 / C2 / C3 independent unit suites | PASS | Graph 6/6 by 21:36:35; Diagnostics 8/8 through 21:35:32; Renderer 8/8 through 21:37:07. These exercise internal methods or golden Reports, not the public port. |
| Section delivery 21:39:06–21:39:12 | PASS | 38 C and shared exchange tests + 1 shared contracts test, 0 skips/failures. Log `6ccf583f3f4bb155981c8f105302b86d19c13e8f618142f8f14e721c6fc7fe4b`. |
| Forced section replay 21:39:12–21:39:18 | PASS | All 8 Gradle tasks executed. Same 39/39, 0 skips/failures. Log `a0dcb890b0f6759327515f0e853e673d1a29b9d4abbcdbe062af1c2ef0b9b83f`. |

The tests use a 256 MiB Java heap ceiling. An independent fresh JUnit process ran `ExchangeTest.delivery` and normal provider fingerprint cases in 0.615 s, peak process RSS 155,216 KiB, 21:38:47Z (log `e096a3a1402ea7546bee77ebd5408b73fa1a01f79bc063b521ee1fb159a3353a`). A separate 16-pack report-expansion suite peaked at 239,404 KiB process RSS. RSS includes non-heap memory; neither is a universal bound or an installed CLI benchmark.

**Optional Linux socket-denied replay** after Gradle exits, with the system libseccomp already available. This *test-only* helper restricts only its own child, first verifying that AF_INET/AF_INET6 creation fails with EACCES; it does not contact any host. It deliberately does not run the build under this filter. This supplements, not replaces, Gradle offline checks. Source review found only in-memory output streams in the report path.

```sh
CP="inspection-report/build/classes/java/main:inspection-report/build/classes/java/test:inspection-report/build/resources/main:contracts/build/classes/java/main:$GRADLE_USER_HOME/b2j/*"
python3 -I docs/stages/02/sections/C/socket_guard.py "$JAVA_HOME/bin/java" "$CP"
```

21:40:32–21:40:33Z: PASS (8/8, no skips), helper SHA-256 `968e9207cb79ee9ba3d48280d72c574502bcc9cf26a38f5fc49732cb62cfd8e2`, log `783868c9054f9f0bf875a0a307b8990b9ed620bba274fdba82ff8d80095ed2e2`. Kernel refusal of an optional tracer and one invalid provisional run are documented in [BLOCKERS](BLOCKERS.md); no claim of a complete syscall trace.

## Boundary and falsification matrix (D108)

| Criterion | Verdict | Actual observation |
|---|---|---|
| I-BC FULL / SOLO | PASS | Two reciprocal MATCH plus EXTERNAL, no cycle issue; SOLO MISSING and EXTERNAL. Named module availability is never inferred. |
| I-BC version / repeated identity | PASS | RP 2.0.0 produces VERSION; red/rose produce AMBIGUOUS (both candidates, no winner), then two PACK-DUPLICATE. Cross-pack reused module IDs remain valid. |
| I-BC malformed input | PASS | Own module as header, null/schema errors, case/prefix aliases, malformed paths, ownership, sorted order, families/pointers, bad hash/control text all refuse a bundle. Sizes/caps tested separately. |
| Groups | PASS | All candidates (including VERSION and AMBIGUOUS) connect undirected components. No EXTERNAL/MISSING links; one PACK-SEPARATE on first outside manifest. Independent oracle agrees on 96 mixed graphs. |
| I-CA COMPLETE / ISSUES | PASS | Golden records checked without treating sample prose as a protocol. Real provider echoes Inventory; JSON equals Report, log contains exact traces, HTML equals OPEN + escaped log + CLOSE. |
| I-CA mutations / inert text | PASS | Markup-like text, ampersand, quotes and astral characters remain data. Swapped JSON, changed resolution/status, independently altered HTML and deletion of a required trace even from both text views fail the test oracle. The C provider does not accept caller-supplied report strings or publish files. |
| Limits / cancellation | PASS | Accept exactly 2,048 files, 32 MiB total and 4,096 definitions; reject excess. Exact encoded-byte caps tested, including output exceeding 8 MiB only after HTML escaping (16 packs × 64 needs × 16 candidates). Explicit interrupt wins; injected clock and clock-driven mid-render cancellation exercise deadline paths without sleeping 30 seconds. |
| Determinism / correspondence | PASS | Repeated and concurrent renders agree. Changing one definition ID changes all three texts but not edges; two definitions remain two observations in one geometry file. MCADDON wrappers remain visible. Same provider instance remains reusable after a failure. |
| Real I-AB reader, publication/races, installation, third-party corpus, game, Windows | UNTESTED | Not the C endpoint; no integration, external dataset or game run. See [acceptance plan](../../ACCEPTANCE_ES.md). |

A separate private fault injection changed only the classification of a unique, wrong-version candidate to MATCH; no variant was published. At 21:39:59.283–21:40:01.758Z, ExchangeTest.delivery and the independent graph oracle both **PASS → FAIL (expected) → PASS** when the correct class was restored. Correct vs mutant source SHA-256: `a97a5e870eeeef711e4ecf8f7e590f8542cc4685d0c3a6369abbc651a0f663d5` / `e05491458f200942a487d350cf5af051ab0792699b112cef45d95f0e5a7b704b`. Log hashes in order: `8242e89734ee333d618f925a9f8cc2fb68fa4e85980dd0b65a93e658bd03ae7a`, `88ebee2e790855b4f61b3c30907f41bedf26399f5f00949af94d607e3f421e4a`, `0d5c0fa1b8b301298cea959707d31da54a8365003575cf308efb3b114a175de1`.

## Render fingerprints

From the real Reporter on synthesized/known inventories, not from a mocked producer or an installed application. All three files are UTF-8 with final LF. Run `ProviderEvidenceTest` to obtain sizes and SHA-256; order is **JSON / log / HTML**. Repeated by a separate JVM on the normal cases.

| Case | Bytes (JSON/log/HTML) | SHA-256 (JSON / log / HTML) |
|---|---|---|
| FULL | 1905/2237/2372 | `d6c0f3ddacfcd89f2300299658d13e66139926d06e5ea4c96e4376db5d3ab76a` / `cdedf67c850c3590387ad746aa5ba198c0fba0b6bc33bb4b08207728134c7843` / `3045f2a98b388595347527be917c117218824cf29edbc05e38bc405b9e67173c` |
| SOLO | 1243/1619/1754 | `b9deb460496f836e67e7179695b2d5cb7b01a4de594401e4a386f2fe56ce56d3` / `3dbe4c9c9f2db667e6ba988b0a5474aeb105a932c0b9616627493d52c2fd83ad` / `bcea9501b81edadcede55bbfc03028238beb51f5bc085b42e796151f8ae0892a` |
| VERSION | 2242/2503/2642 | `5ee87998b2dc46186dbe44da76a7be6e70ffc9453fd79a66014028a7acdc9d18` / `be72c5ae5fd8e40ee467c3f0e768f62cec0271c66da5d02533451fab2e9dbdb9` / `afaf8686fcb9ba709d4210e9930715d2d24cdf7f4b844782387cece88aba330c` |
| ID-MUTATION | 1909/2241/2376 | `fd7dcbedf9e1eabab99bb8bc9d3229f9f605caab6e2bfe750c572af14660920d` / `904e6083d09be10419d26206359b32fb25d4b7015d2fe7432655b3b7307dd7c7` / `87f5f61930eaf21e8261e297e4e3057ce3cec03dedbc595c01675463bed4fd01` |
| WRAPPED | 2063/2395/2530 | `59841fc6f3bef1d84b63e75c38b212e3cb5cdaae5fec24ab9e3d3dd85c2b7054` / `b1ece3b41c2c82dd55121175fc4bc16d9bf75dd65adec88d3bec928dbdf41924` / `de574e16666a7121358ee644305c64b3d2be2aabc1c853ebdaed6ffcfe62a9a3` |

## R1 · declaration witnesses and input boundaries

**Scope.** [Verification issue #22](https://github.com/UserTxmi/Bedrock2Java/issues/22), C-side contrast with [#23](https://github.com/UserTxmi/Bedrock2Java/issues/23), same [draft PR #19](https://github.com/UserTxmi/Bedrock2Java/pull/19). On 2026-12-19 from 22:06 UTC the native remote and authenticated repository / PR agreed: push permission, existing `section/02-c` `868bfa31cc993772144c3a8fd3440241a3b9eb35` (tree `d42f2b7d03eef34c0c93ce73dc4b46d1f35f8dd0`), open draft targeting `stage/02` `e00c435e4c8c9ac47fd0d2ef1002af607599a1b4` (tree `c176b7978f2f1cbd2acf674ad26dc804fc3365d1`). The section descended from the frozen base. No workflow files, push/pull-request runs at the starting head, conflicting issue/PR event or unincorporated section progress was found. The second native ref check at 22:13:08Z returned both original SHAs. Only that section ref can advance, non-force against the observed head. The PR identifies the final published commit and tree; this section does not claim acceptance.

**P01 and scope of the oracle.** Reused the real `ServiceLoader` Reporter, immutable inspect/v1 DTOs, `Samples.golden`, independent escape helper and pinned JUnit; no dependency or renderer change. Existing tests checked source/index, resolution and candidate as unrelated substrings. A DEP-MISSING finding alone could satisfy those checks. The strengthened test matches each declaring manifest and numeric index to **one** row, consumes its complete selector, requested version/requirement and resolution, and checks exactly the ordered candidates belonging to that row. It rejects missing/extra/duplicate declarations and orphaned or reassigned candidates. Free text elsewhere is not evidence of that relationship. Both compact common examples with inline candidates, and the actual renderer with following candidate records, pass. No global exact-log template is used; this is a C-side test of the two exercised formats, not a new parser or constraint on consumers. No sibling provider or implementation was consulted.

**Before/after (D108).** In each mutation the Report, machine JSON and diagnostic were retained. Only the human log changed; the fixed HTML envelope was regenerated from that log with the independent contract escape. A rejection below means the test oracle rejected a corrupted representation; the real Reporter emitted the original, not the mutation.

| Criterion tested on the installed Reporter output | Starting oracle | Revised oracle |
|---|---|---|
| Intact SOLO/FULL, distinct same-value needs and both shared COMPLETE/ISSUES examples | PASS | PASS |
| SOLO: remove only the MISSING relation; issue code `DEP-MISSING`, source plus `/dependencies/0`, detail, remedy and JSON stay intact | **FAIL**: mutant accepted; a red test expected AssertionError but none was thrown | **PASS**: mutant rejected; the unmodified original still passes |
| FULL: separately remove forward MATCH, reverse MATCH, EXTERNAL; remove either of two identical declarations by index | PASS on individual losses probed (already rejected); do not count as newly found gaps | PASS; duplicate the first index in place of another as a same-count control |
| Drop a candidate; leave its path elsewhere; switch candidates across reciprocal edges | FAIL on the independent before probes | PASS; candidates belong to that declaration, not to the inventory at large |
| Change UUID/module selector, required version or resolution in both human views only; prefix extensions must not suffice | FAIL on the independent before probes | PASS; unchanged evidence in other rows cannot satisfy the changed field |
| Real I-BC: 64 ASCII letters in an ordinary component pass / 65 alone exceed the limit; 57/58 letters + `.mcpack!/manifest.json` | PASS; the virtual marker is excluded from the component length, not from the virtual path | PASS; each one-over case raised `LIMIT-001` without a Bundle, then the unchanged valid input still succeeded |
| Real I-BC: 160/161 Unicode scalars, including 🍋, in pack name, definition ID, module name and requirement | PASS, no changed production behavior needed | PASS in all four separate pairs; valid data echoed identically and isolated excess produced no receipt |
| `moduleAsHeader()` → CONTRACT-001; RP version 2.0.0 → VERSION; duplicate red/rose → AMBIGUOUS + two PACK-DUPLICATE; disjoint groups | Existing coverage preserved | PASS on real port, including independent graph comparisons |

The I-BC tests hash actual, inert in-memory JSON bytes to construct plausible Inventory receipts. No B was used. The check concerns observable DTO invariants, not parsing source files. Production `inspection-report/src/main` tree `b7a75132a9f013bc4bc4b0326f58329f87069f57` and common `conformance/inspect` tree `a461fcc8399b0e8eb5c408212001c59c6583c5ca` are unchanged from the R1 start. The tested code checkpoint [`b9993e30db00d2d8910393ebc248fbd7ec200c1a`](https://github.com/UserTxmi/Bedrock2Java/commit/b9993e30db00d2d8910393ebc248fbd7ec200c1a) has tree `0813765efec06aa4bc05b72ac6aac7c4122315e2` and section module subtree `ea8951459003b8d9c59aad64877c7f6a309f9ade`. The implementation, limits, diagnostics and exchanges did not change.

### Reproduction and UTC receipts

Linux x64 6.18.64, private tmpfs checkout and cache, 9 visible CPUs, Temurin 25.0.5.1+2, Gradle 9.8.2. JDK archive SHA-256 `760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`; Gradle distribution `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`; wrapper `3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`. Bootstrap verified all 11 pins cold and offline; this preparation fetched trusted development inputs, **not** evidence of offline delivery by itself. Verify the receipts only after provisioning as in [TOOLS](../../TOOLS.md):

```sh
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon --version
python3 gradle/bootstrap.py --offline

./gradlew --offline --no-daemon -Psection=C :inspection-report:inspectBase
./gradlew --offline --no-daemon -Psection=C -Pdelivery=true --rerun-tasks check
# Wait for Gradle to exit before using its compiled classes.
CP="inspection-report/build/classes/java/main:inspection-report/build/classes/java/test:inspection-report/build/resources/main:contracts/build/classes/java/main:$GRADLE_USER_HOME/b2j/*"
python3 -I docs/stages/02/sections/C/socket_guard.py "$JAVA_HOME/bin/java" "$CP"
```

To reproduce the red check, use a **disposable detached worktree of the revised tree**, provision its verified ignored wrapper as above, and replace only the test harness there; do not edit the branch or production:
```sh
f=inspection-report/src/test/java/org/bedrock2java/inspect/report/ReportRendererTest.java
git show 868bfa31cc993772144c3a8fd3440241a3b9eb35:"$f" |
  sed 's/private static void assertProjection/static void assertProjection/' >"$f"
./gradlew --offline --no-daemon -Psection=C :inspection-report:test --tests '*DeclarationMutationTest.soloMissingDeclarationMustSurviveBesideItsUnchangedIssue'
```
The visibility difference exposes the identical old logic to the new same-package test. It must fail because nothing rejected the mutant; the same command on the intact R1 revision must pass.

| UTC on 2026-12-19 | Check | D108 / result |
|---|---|---|
| 22:09:21–22:09:22 | HostProbe and pinned wrapper version | PASS; Linux secure directory stream and expected JDK / Gradle |
| 22:10:33–22:10:40 | Historical oracle, red assertion | FAIL expected: one test, one failure for wrong acceptance, not for a crash or infrastructure issue |
| 22:10:40–22:10:45 | Frozen base `inspectBase`, separate clean worktree, no C implementation | PASS 7; 1 shared provider-delivery test intentionally skipped |
| 22:11:25–22:11:31 | Revised mutation + renderer classes | PASS 17/17, including the same SOLO test and both untouched common examples |
| 22:12:13.953–22:12:20.738 | Section-head `inspectBase`, not the original base probe | PASS 49; 4 intentionally skipped (shared delivery, delivery-only graph and two port-review tests); no failures |
| 22:12:20.755–22:12:26.823 | Offline forced `-Pdelivery=true --rerun-tasks check` | PASS 54/54 (53 C incl. shared conformance + 1 contracts), zero failures/errors/skips; measured Gradle child peak RSS 533,676 KiB |
| 22:12:26.853–22:12:28.161 | Post-Gradle filtered JVM `-Xmx256m` | PASS 31/31, zero skips; AF_INET/AF_INET6 creation denied with EACCES, filter inherited; peak RSS 275,108 KiB. Includes 96 seeded graph inputs, escaping, interruption, limits and five unchanged output-fingerprint triples |
| 22:12:44–22:12:47 | R4's separately compiled independent replay / socket-denied C + shared suite | PASS 53/53, zero skips, same five triples. Separate run, not added to the delivery count |

### Independent reviews and integrity

Three direct workers (configured `gpt-6.2-astra`, reasoning `max`; no recursive or sibling delegation) ran in separate worktrees. Coordinator-observed starts: author/consolidator 22:06:02Z, I-BC author / non-author I-CA R3 reviewer 22:06:21Z, reinforced R4 reviewer 22:06:35Z, with all three observed running at 22:06:36Z. Only the consolidator published. R4 independently checked the I-BC test, controls, real provider and absence of production/contract changes. These are technical reviews, **not GitHub approvals or director acceptance**.

* R3: same independent source and real Reporter before (22:10:09.790–22:10:10.065Z) and after (22:11:41.571–22:11:43.514Z). Five intact controls passed both. Detection improved from 4/12 to 12/12 corruptions. The old checker already detected the three individual FULL losses and an indexed identical-need loss. Log SHA-256 before `d2c4e10a12686214d4e982faacbdf776e4550e0543ae4e93853545313ebeebab`; after `3122aaaea46d52d10a3320233f733547592b81e757351b2c252f85c1a3ebc114`. Independent exact-payload I-BC replay 6/6 at 22:11:03.041–22:11:04.177Z; SHA-256 `166201925219999b7b660dd9408807740ebdc45191d3e0247c8aef3c360fdcd3`.
* R4: historical probe 22:09:53–55Z and final probe 22:12:44–47Z. Three intact product controls accepted; 13/13 human-view mutations rejected in final. Independently exercised eight I-BC boundary values and four positive literal/index checks (separator punctuation, supplementary Unicode, indices >9). Historical log `cfa6f1819f3d31a3a66627f4920d06494a8e5ea74ef4cd8fc20ac71d78c4b23f`, final `4df864a2839f9c33af115f1c9854c9efa8b6ffaa705b7c7253d8504ba64ae9d7`, post-Gradle 53-test log `b598448c0f00928e6487d0f650fb7027def9b9c82f7bc196e71206017323819b` (all SHA-256).
* The SOLO omission retained JSON `b9deb460496f836e67e7179695b2d5cb7b01a4de594401e4a386f2fe56ce56d3`. Changed log `184bd96285d5abadc966b17e826103eb3f5e9901ba6cbbb932c4cc1122ea96f0`, escaped HTML `4943dd70e430a2f86fbe86bc7da6aa76fd60542b1faf73bb372d7d682a87ad81`. The unmodified FULL/SOLO/VERSION/ID-MUTATION/WRAPPED fingerprints match the preceding table byte for byte.
* Historical red-test XML `3b917c4198d7851165d57aca5c3b565dbfebe3a2695e02a062b6b1302c8395c5`; head infrastructure log `50cacd8366c951dfd1409b21e695bf3efdc24fe2bef6faa4e556e2b4cfab9343`; forced delivery log `7d0515fd3525e39540f0c978820cd34071aaff10921651501e881dd64866552d`; targeted post-Gradle log `97140203f5b136d3973cfd886572a62e480d4e04d0d3afc6f5aaa51c06515150`. Logs include run-specific timing; output content fingerprints, not repeated raw log hashes, are the deterministic criterion.

**Limits.** No producer defect, shared-contract discrepancy, or unresolved C blocker was observed. **UNTESTED and outside scope:** A, B, CLI publication or exit behavior, physical source ingestion, real add-ons, Windows and integration. A section-side oracle is not proof of consumer behavior or acceptance of the stage. Neither issue was changed or closed.
