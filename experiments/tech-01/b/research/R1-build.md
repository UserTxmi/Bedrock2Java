# B-R1.2 · Verification lifecycle correction

Scope: Linux x86-64; private section-B cache and independent worktree. Parent
`9606e736feda9b982b6061234df90fc6bae0743e`, tree `95399b3b7aa2c73da9a31757c88f65e02407f06c`;
unchanged 27-file contract manifest. No new libraries: existing Gson 2.15.0 and Palantir JavaPoet 0.24.0
(verified SHA-256) are test-only; Jackson versions and the production artifact inputs are unchanged.
P01: reused the existing Gradle Java plugin, standalone Java tests, JavaPoet probe and two Python suites
rather than introducing JUnit or another framework. Full section acceptance, final tested tree and
artifact hash are recorded separately by B-R1.3. Earlier evidence is retained and is not R1 acceptance.

## Observable criteria and intermediate evidence (2026-12-18 UTC)

| Criterion | D108 | Observed evidence |
|---|---|---|
| Baseline `compileTestJava check build` succeeds from clean B, provisioned cache | FAIL | 23:12:49–58Z, Gradle 9.8.2 exited 1: seven Gson reference/import errors in JsonPolicyTest. The pinned Gson JAR existed; only the custom parser source set could see it. No later task is credited. |
| Corrected normal test sources compile; check and build succeed | PASS | 23:14:05Z series, 6 executed Gradle tasks, build successful. Gson is declared in testImplementation, not implementation. |
| Parser comparison really runs | PASS | `:jsonProbe` ran JsonPolicyTest, 11 PASS lines including strict Gson comparison. |
| Typed-domain tests really run | PASS | `:domainProbe` ran ItemPipelineTest, 27 PASS lines and explicit total. |
| Descriptor generated twice, compiled and checked against input | PASS | Standalone JavaPoet probe compiled two descriptors and checked their fields, with edited values; deterministic original source SHA-256 `89a0a711dbed2f0960abd5a4c6f2584cd0c817ebaf476894899b523c936bf314`. |
| Artifact audit checks the actual built JAR | PASS | 12/12, including no Gson or JavaPoet bundled; with old B product unchanged, JAR SHA-256 `a04992d1040a2590f0c7bead2fe0e7509b63ad3b5b8ae21e7671a36d23540266`. |
| Original converter meets occupied-output diagnosis under concurrent publication | FAIL | 23:14:25Z, intermediate strengthened suite recorded two process exits [0,1] versus required [0,3] with OUTPUT-001 for loser. The verification command failed; this run was 27/28, not an assembled PASS. Corrective classification is owned by B-R1.1. |
| Wrong but well-formed diagnosis and wrong exit code are both rejected by harness | PASS | Two separate synthetic assertion controls: ITEM-002 instead of ITEM-003; exit 1 instead of 3. |
| Preflight actively reads permitted JAR, not metadata only | PASS | Supplying a regular, visible empty file as the designated JAR failed closed before launching the CLI (no ZIP bytes). The successful preflight also parsed the permitted JSON manifest and observed ENOENT on all five real oracle paths and EPERM for socket creation. |

The Gradle plugin's default JUnit-style `test` is explicitly disabled (these are main-method tests); its
`SKIPPED` status, compilation, `NO-SOURCE`, and dependency downloads count as **zero** executed tests.
Look at per-criterion probe output and the harness's JSON instead. `--verify` propagates subprocess
failures, checks for missing/duplicate report rows and forces the Gradle verification programs to rerun.
Use both commands and the additional R1 profile suite in [the runbook](../README.md). Run each profile on
a clean clone with private writable output parents. For an offline replay retain only the provisioned
B cache; no access to A/C or unrestricted converter fallback is needed.
