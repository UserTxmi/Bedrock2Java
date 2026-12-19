# E01 development and P01 selection record

Use a trusted checkout at the assigned SHA, private empty development cache, Python 3.10+ and a verified JDK 25. No global changes. Set JAVA_HOME and put its bin first on PATH. Use a short path. In a POSIX shell:

```sh
export GRADLE_USER_HOME="$(mktemp -d)"
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon -Psection=A check
```

PowerShell (after setting JAVA_HOME and PATH):

```powershell
$env:GRADLE_USER_HOME = Join-Path $env:TEMP ([guid]::NewGuid().ToString())
py -3 gradle/bootstrap.py
java gradle/HostProbe.java
.\gradlew.bat --no-daemon -Psection=A check
```

Replace A with the assigned letter. The first command that uses Gradle needs a verified distribution or network. The wrapper fetches the pinned ZIP even with `--offline` if absent. Before disconnected replay, prepare it and run `python3 gradle/bootstrap.py --offline` to recheck the local JARs. Use `--offline` on Gradle too. Do not reuse an untrusted writable cache. With a verified installed Gradle 9.8.2, `gradle` can replace the launcher after bootstrap. Record actual environments, limits and any failures. These checks do not resolve game dependencies. Run `-Pdelivery=true` at handoff: an absent provider must fail, not pass. Add actual behavior tests; the common check is a floor.

## Locks and attribution

The [lock](../../../gradle/e01.lock) is the exact development artifact catalog: SHA-256 plus release path from Maven Central or the official Gradle tag. No transitive or dynamic resolution. The generated Gradle 9.8.2 scripts retain Apache-2.0 notices. The untracked wrapper is checked against [Gradle](https://services.gradle.org/distributions/gradle-9.8.2-wrapper.jar.sha256); [ZIP hash](https://services.gradle.org/distributions/gradle-9.8.2-bin.zip.sha256) in wrapper properties. No bundled JAR. Never package development caches or tools into the mod.

| Choice / owner | Evidence, limits and alternative |
|---|---|
| [Temurin 25.0.5.1+2](https://github.com/adoptium/temurin25-binaries/releases/tag/jdk-25.0.5.1%2B2) and Gradle 9.8.2 · shared | JDK GPLv2 + Classpath Exception, Gradle Apache-2.0. Retain tested versions rather than floating tools. Linux x64 hotSpot tar.gz SHA-256 `760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`; Windows x64 zip `849d380ab0a64d9098e7d3a2de28beb73841c3b255c8284f019ccd8748c5eb5b` from published checksum, not a Windows test. |
| JUnit Platform console standalone 1.14.1 · shared | EPL-2.0, development only. Jupiter tests via Gradle platform, one verified archive instead of manual assertions or dynamic transitive resolution. Check included notices before any redistribution. |
| Picocli 4.7.7 · A | Apache-2.0. Evaluate help, invalid options, explicit defaults, no argument-file expansion or external config surprises. Compare small parser; no mandatory use if not needed. |
| Jackson core/databind 2.23.1, annotations 2.23 · A/B/C | Apache-2.0. TECH-01 strict parsing evidence; recheck duplicate names, token types, budgets and escaping. Do not assume default Jackson or Gson parsing is safe. |
| Palantir JavaPoet 0.24.0 · C | Apache-2.0. Prefer reviewed typed Java emission over source interpolation; repeat quoting and compilation tests with real plans. |

These are pinned project releases, not claims of latest versions or permanent support. No paid services. At each adoption record upstream activity and advisories as of UTC, license and notices, scope, actual minimum test, cost including size/cache, alternative, disposition and review trigger. Reopen on incompatibility, vulnerability, license or target change. Do not add a shared dependency unilaterally.

## Reviewed starting points

- [Bedrock-Port-Toolkit](https://github.com/UserTxmi/Bedrock-Port-Toolkit/tree/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port) MIT: inspect port_cli.py, reader.py, planner.py and generator.py. Adapt reporting, reference resolution and plan boundaries after review; no Python runtime dependency or wholesale copy. Do not modify the reference.
- [Fabric example](https://github.com/FabricMC/fabric-example-mod/tree/2ae3675a718835ca03da63c7d5da92766e26ddbb) CC0: compare structure only; replace its snapshot Loom with **1.19.6**. Target Minecraft Java **26.3**, Fabric Loader **0.20.1**, Fabric API **0.169.0+26.3**. C must verify target dependencies, licenses, wrapper, integrity and build separately; no game redistribution. See [research evidence](../../research/TECH-01-CLOSURE.md).
- [OpenJDK Windows provider](https://github.com/openjdk/jdk25u/tree/jdk-25.0.5%2B1/src/java.base/windows/classes/sun/nio/fs): WindowsDirectoryStream implements DirectoryStream, not SecureDirectoryStream. The probe checks a disposable temp directory only. A must research native equivalents or fail closed on unsupported hosts. A positive capability flag alone never proves containment or atomic publication.
