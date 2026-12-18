# Plain-Java control (alternative; not Fabric Loom)

On a host where the stock Loom plugin cannot configure, this probe independently answers:
can the generated sources compile against the real target APIs, and what do the resulting
packaged classes and resources contain? It uses the official Gradle Java plugin with
`javac --release 25 -proc:none`. Unlike Loom, it neither prepares mapped game artifacts
nor runs Fabric's specialized tasks. Modern Minecraft 26.3 exposes named classes directly.
Nothing from the compile-only classpath is bundled. This is NOT evidence that the intact
Loom project built or that a game, server, or client ran.

## Prepare once per private cache (Linux)

Use the pinned full JDK and private `GRADLE_USER_HOME` from the
[control setup](../../control/README.md) and prepend `$JAVA_HOME/bin` to `PATH`.
Set `SECTION` to the absolute path of `experiments/tech-01/c` and `PRIVATE` to a newly created,
private scratch directory outside all worktrees (for example, `PRIVATE=$(mktemp -d)`).
Use the **same** private Gradle home
for wrapper provisioning and all subsequent harness invocations. Do not reuse another
section's distribution or assume a matching version uses the same wrapper cache key.

First allow the approved download in that private environment. Verify the C wrapper JAR,
its exact distribution URL and the pinned distribution ZIP hash before executing it:

```sh
set -eu
: "${SECTION:?absolute section C path}" "${PRIVATE:?private scratch path}"
: "${JAVA_HOME:?verified full JDK 25}" "${GRADLE_USER_HOME:?isolated Gradle home}"
export JAVA_HOME GRADLE_USER_HOME
test -d "$PRIVATE"
(
  cd "$SECTION/control"
  printf '%s  %s\n' 3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98 \
    gradle/wrapper/gradle-wrapper.jar | sha256sum -c -
  grep -Fx 'distributionUrl=https\://services.gradle.org/distributions/gradle-9.8.2-bin.zip' \
    gradle/wrapper/gradle-wrapper.properties >/dev/null
  grep -Fx 'distributionSha256Sum=21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607' \
    gradle/wrapper/gradle-wrapper.properties >/dev/null
)
(cd "$PRIVATE" && "$SECTION/control/gradlew" --version)
```

Require `Gradle 9.8.2` and the selected JDK. The wrapper obtains and verifies its own
`https://services.gradle.org/distributions/gradle-9.8.2-bin.zip`; `--version` neither
configures a project nor executes Loom. If needed, follow the private proxy/trust setup in
the control guide; do not disable TLS or alter global configuration.

Prepare the **separate** compile-only classpath once in a directory that does not yet exist.
With Python 3.11 or newer:

```sh
PRIVATE_CACHE="$PRIVATE/verified-classpath"
python3 "$SECTION/tools/prepare-classpath.py" "$PRIVATE_CACHE"
(cd "$PRIVATE_CACHE" && sha256sum -c "$SECTION/tools/plain-java/classpath.sha256")
```

Only pinned public artifacts are fetched. Mojang files use upstream size/SHA-1 in
SHA-256-pinned metadata; Fabric JARs use published SHA-256. The harness checks all 56
locked SHA-256s. Do not distribute this cache or its JARs.

## Offline Gradle build, once per generated project

Set `PROJECT` to the absolute path emitted by C and `NEW_HARNESS` to a different, absent
directory under private scratch for each case. Check that the generated wrapper bytes and
properties, including the distribution URL/cache key, match the C control before invoking it:

```sh
set -eu
: "${PROJECT:?absolute generated-project path}" "${NEW_HARNESS:?absent harness path}"
if [ -e "$NEW_HARNESS" ] || [ -L "$NEW_HARNESS" ]; then
  echo "Refusing an existing harness destination." >&2; exit 2
fi
cmp "$SECTION/control/gradlew" "$PROJECT/gradlew"
cmp "$SECTION/control/gradle/wrapper/gradle-wrapper.jar" "$PROJECT/gradle/wrapper/gradle-wrapper.jar"
cmp "$SECTION/control/gradle/wrapper/gradle-wrapper.properties" "$PROJECT/gradle/wrapper/gradle-wrapper.properties"
cp -R "$SECTION/tools/plain-java" "$NEW_HARNESS"
"$PROJECT/gradlew" -p "$NEW_HARNESS" --no-daemon --offline --console=plain \
  -PverifiedCache="$PRIVATE_CACHE" -PgeneratedProject="$PROJECT" clean build
```

`$NEW_HARNESS/build/libs/b2j_probe-0.0.1.jar` is a **Gradle Java diagnostic JAR**, not a
Loom output. Inspect it separately. Neither this build nor a later registration test changes
the generated project's `report.json`: its only evidence level remains `GENERATED`.

Gradle `--offline` is a dependency-resolution mode, not a network sandbox. It does not
provision the wrapper, disable network access for all processes, or prove that egress is
blocked. A verified replay with OS-enforced network isolation is a different criterion
and remains **UNTESTED**. Do not change network policy for R1.

**R1.2 wrapper receipt (not a build).** On 2026-12-18 23:14:38–23:14:48 UTC, Debian 13
x86_64, provisioned an empty private Gradle home with the section C wrapper from commit
`47cc5bb7eb7f7be30f9786b14bab35ccc2ad3883` (tree
`5c2bbfab1bf902fceef8fa47e55290ef6729fd9b`). Checked the wrapper digest, URL and
distribution hash above, then ran `"$SECTION/control/gradlew" --version` in private scratch:
exit 0, Gradle 9.8.2, Eclipse Adoptium launcher JVM 25.0.5.1+2-LTS. This receipt is for
wrapper provisioning only, not a second Gradle Java build, a Loom replay or a network-isolation
test. The [C1/C4 measurements](../../evidence/C1-C4.md) identify the original builds.
