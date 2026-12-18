# A5 · Reproduce the independent section-A smoke

This does **not** build a converter, game client, server, Fabric mod, or another section. Use a new checkout of the immutable section commit given in the PR handoff and a private, empty work directory per run. No sudo, global installations, system trust or permissions changes. Do not use an untrusted input as a build script. Keep downloads, JDK, Gradle cache, outputs and logs out of Git.

## Linux x86-64

Requirements: Git, Bash, curl, tar, sha256sum, Python 3. The commands below assume you are already in the checked-out `experiments/tech-01/a` directory. Verify the wrapper and distribution **before** trust; verify the JDK **before** extraction. A fresh copy of `smoke` must not contain a previous build directory or project cache. Anyone fetching the source independently should also verify the handed-off SHA and the frozen plan manifest.

```bash
set -euo pipefail
SECTION="$PWD"
WORK=$(mktemp -d)
export JAVA_HOME="$WORK/jdk" GRADLE_USER_HOME="$WORK/gradle-home"
mkdir "$JAVA_HOME" "$GRADLE_USER_HOME"
URL='https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_linux_hotspot_25.0.5.1_2.tar.gz'
curl --fail --location --proto '=https' --retry 2 "$URL" -o "$WORK/jdk.tgz"
( cd "$WORK"; echo '760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0  jdk.tgz' | sha256sum -c - )
tar -xf "$WORK/jdk.tgz" --strip-components=1 -C "$JAVA_HOME"
export PATH="$JAVA_HOME/bin:$PATH"
java -version; javac -version; jar --version
mkdir "$WORK/probe"
javac --release 25 -d "$WORK/probe" "$SECTION/probes/ReleaseProbe.java"
jar --create --file "$WORK/probe.jar" --main-class ReleaseProbe -C "$WORK/probe" ReleaseProbe.class
java -jar "$WORK/probe.jar"    # prints release-25-ok
cp -R "$SECTION/smoke" "$WORK/smoke"
cd "$WORK/smoke"
sha256sum -c "$SECTION/wrapper.SHA256SUMS"
# The BAT checkout is CRLF by .gitattributes. Its canonical Git blob uses LF.
```

On the measured Dot cloud only, the existing loopback HTTPS proxy and system Java CA store were required. Set `export GRADLE_OPTS="$(python3 "$SECTION/scripts/cloud-proxy-options.py")"` for this process environment. The helper replaces stale Gradle proxy flags, rejects credential-bearing URLs, and does not edit global settings. On an ordinary host with direct HTTPS, no helper is needed. Use only your approved route; do not disable TLS or print proxy configuration. A standalone `gradlew --version` can itself download the distribution: do **not** run it on the cold user home before the cold measurement.

```bash
FLAGS=(--no-daemon --no-build-cache --no-parallel --max-workers=2 --console=plain --dependency-verification=strict --rerun-tasks)
for phase in cold warm offline; do
  EXTRA=(); if [ "$phase" = offline ]; then EXTRA=(--offline); fi
  python3 "$SECTION/scripts/measure_linux.py" --label "$phase" --record "$WORK/$phase.json" -- \
    ./gradlew "${FLAGS[@]}" "${EXTRA[@]}" clean build
  # Verify JUnit results, Java-25 artifacts and distribution contents before the next clean.
  python3 "$SECTION/scripts/verify_smoke.py" . | tee "$WORK/$phase-artifacts.json"
done
```

If you also want to run the application entry point (separate from the timings):

```bash
./gradlew --offline --no-daemon --dependency-verification=strict :smoke-app:installDist
./smoke-app/build/install/smoke-app/bin/smoke-app    # Bedrock2Java smoke: sample
```

Keep a fresh work directory when repeating all three phases. One initially empty Gradle home is shared across the three, not three separate homes. An online cold download can still benefit from an external proxy cache. The `--offline` phase does not by itself block sockets. The first-party wrapper enforces its pinned distribution digest. The cold, warm and offline evidence is summarized in the section results, not a promised timing or memory limit.

## Windows x64 · procedure provided; execution UNTESTED

PowerShell 7+, Git, Python 3 with the Windows launcher (py -3), built-in ZIP support and HTTPS. Start with a fresh clone using `git clone -c core.autocrlf=false --branch research/tech-01-a https://github.com/UserTxmi/Bedrock2Java.git section-a`. This setting applies only to that clone, including later checkouts. In it, run `git switch --detach <verified-handoff-SHA>`, then enter the section directory. The repository attributes keep the BAT checkout CRLF and its canonical Git blob LF. Use a new temporary folder. The following commands set process environment variables only:

```powershell
$ErrorActionPreference = 'Stop'
$section = (Get-Location).Path
$work = Join-Path ([IO.Path]::GetTempPath()) ("b2j-tech-a-" + [Guid]::NewGuid())
New-Item -Type Directory $work | Out-Null
$inventory = Get-Content (Join-Path $section 'toolchain.json') -Raw | ConvertFrom-Json
$pin = $inventory.jdk.'windows-x64'
$zip = Join-Path $work $pin.file
Invoke-WebRequest -Uri $pin.url -OutFile $zip
if ((Get-Item $zip).Length -ne $pin.bytes -or (Get-FileHash $zip -Algorithm SHA256).Hash -ne $pin.sha256) {
    throw 'JDK download did not match the pinned artifact'
}
$prefix = Join-Path $work 'jdk'
Expand-Archive -LiteralPath $zip -DestinationPath $prefix
$env:JAVA_HOME = Join-Path $prefix 'jdk-25.0.5.1+2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$env:GRADLE_USER_HOME = Join-Path $work 'gradle-home'
New-Item -Type Directory $env:GRADLE_USER_HOME | Out-Null
foreach ($bin in @('java','javac','jar')) {
    & "$env:JAVA_HOME\bin\$bin.exe" --version
    if ($LASTEXITCODE) { throw "$bin version check failed" }
}
$probe = Join-Path $work 'probe'
New-Item -Type Directory $probe | Out-Null
javac --release 25 -d $probe (Join-Path $section 'probes/ReleaseProbe.java')
if ($LASTEXITCODE) { throw 'release 25 compilation failed' }
jar --create --file "$work/probe.jar" --main-class ReleaseProbe -C $probe ReleaseProbe.class
if ($LASTEXITCODE) { throw 'packaging failed' }
java -jar "$work/probe.jar"
if ($LASTEXITCODE) { throw 'probe failed' }
Copy-Item (Join-Path $section 'smoke') (Join-Path $work 'smoke') -Recurse
Set-Location (Join-Path $work 'smoke')
Get-Content (Join-Path $section 'wrapper.SHA256SUMS') | ForEach-Object {
    $sum, $path = $_ -split '  ', 2
    if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $sum) { throw "Wrapper mismatch: $path" }
}
$flags = @('--no-daemon','--no-build-cache','--no-parallel','--max-workers=2','--console=plain','--dependency-verification=strict','--rerun-tasks')
foreach ($phase in @('cold','warm','offline')) {
    $extra = @()
    if ($phase -eq 'offline') { $extra += '--offline' }
    $t = [Diagnostics.Stopwatch]::StartNew()
    & .\gradlew.bat @flags @extra clean build
    $code = $LASTEXITCODE
    $t.Stop()
    "phase=$phase exit=$code wallSeconds=$($t.Elapsed.TotalSeconds)"
    if ($code) { throw "Build failed: $phase" }
    py -3 (Join-Path $section 'scripts/verify_smoke.py') .
    if ($LASTEXITCODE) { throw "Artifact or JUnit verification failed: $phase" }
    Get-ChildItem -File -Recurse -Filter *.jar | Where-Object { $_.Directory.Name -eq 'libs' } |
        Get-FileHash -Algorithm SHA256
    Get-ChildItem -File -Recurse -Filter 'TEST-*.xml' | ForEach-Object {
        ([xml](Get-Content $_.FullName -Raw)).testsuite | Select-Object name,tests,failures,errors,skipped
    }
    Get-ChildItem $env:GRADLE_USER_HOME -Recurse -File |
        Measure-Object -Property Length -Sum | Select-Object Count,Sum
}
```

Pin any CI runner image and actions by reviewed immutable identifiers. A complementary **Windows** job would use only read-only repository access, no write/deployment secrets, a fresh cache for cold, then one workspace/cache for warm and Gradle offline; collect test XML, output hashes, inventory, timing and OS-native job/process-tree memory. Use this runbook, not a system-wide installer. No workflow, cloud Windows host or billing was activated by section A. A fresh host, an OS-level disconnected replay and Windows-native measurements have distinct acceptance criteria.
