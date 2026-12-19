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
