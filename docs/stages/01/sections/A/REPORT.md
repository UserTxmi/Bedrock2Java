# E01-A · application, host and reports

**DOT 01 · 2026-12-19 UTC · draft [#10](https://github.com/UserTxmi/Bedrock2Java/pull/10), not stage integration or acceptance.** Frozen base `047789f07fec1e801d27ca622004c34acd553138` (tree `376ec568a2b170e0dd7834267bb12e8247cab47f`, direct parent `dbcca06a6cc4c1eef97ca700f6d427ad8a56123d`). Both existing named branches pointed at the freeze during preflight; no prior section commits or PR needed recovery. The GitHub connection could read and reported push access; conditional writes to section/01-a and actual draft creation later established the needed access. Three registered workflows had unrelated branch-specific push triggers. No workflow was dispatched; no branch was recreated, forced or merged.

## What the operator gets

* One `Ports.Application` provider with a `main` that selects exactly one trusted classpath provider per SPI; missing or duplicate providers are operational failures. No input scanning, JS execution, classpath lookup in the current directory or test provider in the production install. Four switches, strict default, bounded capture/analysis, injected immutable ports, explicit reason codes. Cancellation preserves the interrupt, stops publication and returns 130.
* [Host boundary and platform evidence](../../../../../host/README.md). A2 provides open, snapshot, private workspace/cache, failure report directory, descriptor-pinned receipt enumeration and atomic no-replace publish. This A1/A2 handoff was agreed before combining writers. A3 owns rendering only. No sibling interface was changed. On supported local Linux the host requires actual capability and ownership/identity checks, not only an OS name. Windows has **no enabled adapter**; no generic Java move fallback.
* JSON schema 1 with every Finding field; static Spanish HTML, text log and diagnostic summary. Success carries only achieved analysis/generation/compilation evidence after verified receipt and publication. Rejection/late failure do not manufacture a JAR or compiled evidence. Only the generated private report basename is shown; never the operator's paths. Known-sensitive markers, absolute paths and controls are omitted. This is not a guarantee that arbitrary malicious free prose can never encode a secret.
* A does not trust success-by-exit. It checks the pinned versions; fresh `project/` and single expected mod filename; actual path set and independent SHA-256 for every file; project structure, wrapper/scripts, allowed properties, metadata, class identity/major, language/model/texture links, ZIP local/central records and original icon bytes. It then adds reports and the host re-reads the sealed producer bytes before publication. This is structural inspection, not execution, semantic proof of arbitrary C-generated Java, process sandboxing or a game test. Trust assumptions: operator controls the installation and appropriate output ancestors; real C must have terminated its own descendants before returning. Same-UID hostile code and privileged system attackers are not claimed contained. Temporary archive inspection occurs inside the private staging parent, no extraction.
* The published tree is never repaired or deleted on error. A later invocation uses a new private workspace. A safe failed conversion keeps a separate private report next to the selected destination; the CLI gives only its generated basename. If guarantees are unavailable, it can only print a sanitized diagnostic; it must not write into an unsafe location.

## Reproduction (qualified Linux x86-64, no game, no releases)

Use a private, trusted checkout of this PR, the pinned JDK and the procedure in [TOOLS](../../TOOLS.md). Run locally on the cloud, not via Actions. The external install directory **must not exist**, its parent must already be private, and it must be outside the checkout. Do not rerun install against an existing directory.

```sh
umask 077
export JAVA_HOME=/trusted/private/temurin-25
export PATH="$JAVA_HOME/bin:$PATH"
export TZ=UTC
export GRADLE_USER_HOME="$(mktemp -d)"
private="$(mktemp -d)"
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon -Psection=A :app:check :host:check --rerun-tasks
./gradlew --no-daemon -Psection=A -Pdelivery=true :app:check :host:check --rerun-tasks
python3 gradle/bootstrap.py --offline
./gradlew --offline --no-daemon -Psection=A -PinstallDir="$private/installed" :app:installPrivate :app:packageTestProviders
"$private/installed/bin/bedrock2java" --help
E01_LONG_CONTROL=1 python3 app/tests/installed_cli.py "$private/installed" app/build/test-only/section-a-test-providers.jar examples
```

The last command creates a separate disposable copy of the private install for **test-only** providers and checks that the original install is byte-identical afterward. Production without real sibling providers returns 1/PROVIDER-001; do not move the control JAR into an operational install. For subsequent warmed runs use Gradle `--offline`; the pinned distribution must already be available. Do not commit or publicly distribute the local JARs. The install task refuses existing destinations and requires POSIX private creation. A static PowerShell 7+ argument-array launcher is supplied (`bin/bedrock2java.ps1 --help`); native Windows install/conversion was not qualified. Do not bypass execution policy, relax ACLs or invoke a conversion on an unqualified host.

## Evidence, 2026-12-19 UTC

| Check | D108 | Observed |
|---|---|---|
| Pinned toolchain and bootstrap | PASS | Full Temurin 25.0.5.1+2 Linux x64, frozen Gradle 9.8.2 wrapper, 7/7 bootstrap artifacts; SHA-256 verified. HostProbe returned SecureDirectoryStream=true. This flag alone is not containment. |
| Frozen fixtures | PASS | 26/26 shared vector and example digests; all shared files unchanged. Scope writes are limited to app/, host/ and these section records. |
| Normal gate, 03:12:21–03:12:37 | PASS | 48 passed, 3 skipped, zero failures. Normal mode skips the two shared delivery cases and Linux cannot run the native Windows guard. |
| Delivery gate, 03:12:37–03:12:51 | PASS | 49 passed, 2 skipped, zero failures: app 15/15; host 33/35 (provider deliberately inapplicable to host, native Windows untested); contracts 1/1. |
| Private CLI and synthetic receipts | PASS | 24/24 fired controls, 03:12:58–03:13:44Z; bounded analysis measured 30.45 s, zero backend calls. Real Linux launcher from an unrelated working directory, including actual SIGINT, missing/ambiguous providers, occupied destination, two writers, late failure, recovery, valid and invalid receipts. See each check/time in [CHECKS.tsv](CHECKS.tsv). |
| Resource snapshot | PASS | Debian 13, Linux 6.18.64 x86-64/glibc 2.41, 9 CPUs visible; 10,206,448 KiB RAM total; at 03:12:40Z 7,617,680 KiB available and 4,033,015,808 B free in scratch. JDK ~317 MB, private Gradle home ~180 MB. Measurements, not quotas, guarantees or peak RSS. |
| Independent R3/R4 | PASS | Consult exact sources, worker roles, intervals and replays below. Tested ordinary bounded inert controls, not operating system penetration. |
| Windows qualification | BLOCKED | No native Windows environment or qualified adapter; native guard/run UNTESTED. Linux policy-selector and denied native capability tested fail closed. |
| Game/runtime, full providers, stage acceptance | UNTESTED | No actual Fabric build, game, native Windows run, profile, release, CI or integration is implied. |
| Source checkpoint | PASS | Reviewed local source `099d15478d204d95860f4ef9b03037d820516c89`; source-only tree `64f0d64c841d71adaaed50dd306075ea584bb04e`; app `c98ab10d48282409e3619b34690bf7e1e9c46808`; host `232450009bbbf0a67709c14fd0b5444e3ebc1e9b`. Remote code checkpoint `04ec62a77e55294b241c4f131de2de18d590708c` (same tree). The later documentation commit changes neither code subtree. |

### Reviews, delegation and P01

The three **direct** workers were configured and accepted as `gpt-6.2-astra` with `max`. No recursive delegation, no more than three active; all three observed running together at **02:59:30Z**. This is orchestration evidence, not independent backend attestation. The assigned project identity is distinct from GitHub user identity.

* **Preflight/CLI/assembly** (e01_pre, from 02:58:03Z through publication): sole remote writer. Separate local branches/worktrees `e01-a1-local` and `e01-a4-local`, base and permissions checked first, five A1 tests on the refined command. Independently read the A3 projections and replayed all four initial tests 03:05:16Z, then the final five in the normal and delivery gates. No local computer.
* **Host** (e01_host, from 02:58:14Z; host revisions through 03:08:16Z and independent replay through 03:12:36Z): A2 author on isolated local `local/host-a2`. Independent review of A3 found two redaction failures in the intermediate revision; final A3 `3087e57` passed 5/5 independent inert controls at 03:11:17Z. Reviewed A4 ZIP bounds, class/source, workspace and atomic operations. Independent private rebuild of `099d154`, bootstrap/HostProbe, then four separate installed-command controls including untouched output and rejection with zero backend calls.
* **Contract, reporting and independent safety review** (e01_review, confirmed active 02:58:24Z; independent machine replays through 03:14:22Z): read frozen e01/v1 plus controls and references before implementation; reviewed A1 property/priority/interrupt invariants, authored A3 on isolated local `task/01-a-t03` after A1 (not its own reviewer). Independently reran synchronized A2 with one winner/one OUTPUT-001, sealed receipt rejection and recovery on final A2 `dc8dcf8`. Reviewed A4, including spool path, class/version, resources and no-replace controls. Separate clean clone of `099d154`, cache/install outside checkout, normal and delivery, own synthetic success receipt with **14/14** independent file digests, matching icon and class major 69, invalid digest JAR-001, Missing, late failure and preserved prior output. Finally reran the 24 installed controls, including an actual 30.48 s deadline. Both private production installations produced the same eight-file manifest `feae5d782fdd7aba5b29c34d620b427c6dd22b0082a18de2fe64e979d32610e7`. No cross-timezone or arbitrary production-output reproducibility claim.

P01: reviewed the frozen MIT [Bedrock-Port-Toolkit](https://github.com/UserTxmi/Bedrock-Port-Toolkit/tree/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port) command, intake, planner and generator; no Python production dependency or wholesale copying. Compared Picocli 4.7.7 (Apache-2.0; 417,640 bytes) against the four-option parser: real test rejected duplicates/unknowns with literal-at handling disabled for expansion. The product parser rejects at-prefixed path arguments and omits the CLI library from the install. Jackson 2.23.1/core/databind + annotations 2.23 (Apache-2.0) supplies strict JSON generation/parsing rather than a home-grown serializer; existing lock retained. JDK XML text writer + restrictive CSP prevents active HTML; see the [OWASP encoding guidance](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html). As of 03:13:20Z, GitHub's global reviewed-advisory API returned HTTP 200 and zero matching entries for each of the three exact installed Jackson coordinates and the evaluated Picocli version. This is not a complete ecosystem advisory review or signer verification. No new third-party native binary. Compare API/Windows alternatives, software licenses, development locks and pinned versions in [TOOLS](../../TOOLS.md) and [host/README](../../../../../host/README.md). Reassess on target, license, upstream advisory, toolchain or filesystem changes.

### Publication and disposition

A1 remote milestone `038654a19860c77de8d6c761f6be5334a61467ad`; A2/A3 checkpoint `654cad76f9142c6a3e8cb99a8ec8eebe422cec2d`. One writer used authenticated object publication and expected-parent, non-force updates on the existing section branch. Remote Git and the draft PR are independently read back at delivery. The final full SHA/tree are supplied externally because embedding a commit's own ID in its content is circular. Verify at any time: `git ls-remote origin refs/heads/section/01-a refs/heads/stage/01`, then in a fresh clone `git rev-parse HEAD HEAD^{tree} HEAD:app HEAD:host` and `git diff --name-only 047789f..HEAD`. No runtime logs, compiled archives, profiles, credentials or secrets are included in this PR.

[Per-check D108 register](CHECKS.tsv) · [Measured hashes](FINGERPRINTS.tsv) · [Limitations and recovery](BLOCKERS.md). No merge or stage acceptance is requested.

## R1 · issue #13 (2026-12-19 UTC)

The R1 correction supersedes the initial section report for the corrected behaviors and counts; the earlier record is retained for audit. See [R1: before/after, commands and reviews](R1.md), [individual D108 checks](CHECKS.tsv) and [fingerprints](FINGERPRINTS.tsv). No stage acceptance or integration.

## R2 · current evidence for issue #13

[R2 report: post-fix, predecessor and limits](R2.md) · [D108 per case](R2-CHECKS.tsv) · [SHA-256 fingerprints](R2-FINGERPRINTS.tsv). This supersedes the earlier optional/subset property policy. Five current, independently generated incomplete projects return JAR-001/1 without publication or changing a previous destination; an ordinary complete and a reordered complete project pass. Exact findings, strict and permissive loss, formatted-name rejection, cache guidance and phase/connection privacy have been checked against the installed section, using a completely separate synthetic test SPI. No product integration or stage acceptance.

## R3 · capture guidance and ES-1 projection controls

The current [R3 report](R3.md) and [before/after D108 register](R3-CHECKS.tsv) supersede the R2 guidance evidence for PATH-001 and distinguish application behavior from test-provider wording. The capture guard, ReportPrivacy and host implementation did not change. Section-only draft, not integration or acceptance.
