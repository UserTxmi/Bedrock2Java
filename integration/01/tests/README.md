# Detached E01 integration crossings

Run from the integration harness. Point `EXAMPLES` at the freshly composed fixed tree's `examples/`; the driver verifies the four frozen input manifests and makes independent renamed copies. It never supplies a plan, vector, expected file, checkout, development cache or test code to the production launch. Use the verified external private installation and JDK referred to in the integration report, not a user profile.

```sh
umask 077
python3 -B integration/01/tests/crossings.py matrix \
  --launcher integration/01/detached.py --examples "$EXAMPLES" --jdk "$JAVA_HOME" --install "$INSTALL"
```

The driver creates fresh private tmpfs roots for every launch and every observer replay. All ordinary commands are equivalent to `bedrock2java convert --input /case/incoming --output /case/out/result --mode MODE --offline`. There is no cache seed. The expected failure for a valid item is therefore CACHE-001 after generation; this is not evidence of a compiled item. Each run checks the three report projections, independent pointer/level/fidelity/ID expectations, achievable evidence, sanitized diagnostics, preservation of input bytes, and absent or unchanged final output. It also tests an intentionally wrong expected pointer against the actual Missing report. The inert unexpected text file contains no executable content.

The **separate instrumented replay** uses a compiled test caller, not a service provider: it obtains the three installed production services, counts calls before delegating to the actual Backend, and returns its observed result unchanged to the Application. It snapshots a bounded manifest of generated project files before the Application discards a failed staging area. Source text, ID and stack, localized literal, item/model resource links, original icon digest, and four decoded Gradle properties are inspected independently. Each original and variation must yield the exact expected 14-path set; pairwise differences identify source-only/resource-only mutations. For a separate invalid-plan boundary test only, the real Analyzer first consumes a new frozen Lima snapshot. The observer replaces the display name in the typed plan with the invalid literal and calls the real Backend with a null Workspace; PLAN-001, generated=false, and no files in the output parent are required. None of this instrumented caller is included in the production classpath. A cooperative decorator is neither kernel tracing nor proof of resistance to malicious same-user code.

## Positive path on a separately qualified host

Use only a new external installation and verified private originals already available. Verify the host and JDK, exact 269-original catalog, private permissions, clean projected cache and isolation first, as specified by the integration runbook. Do not fetch game inputs or reuse old build outputs. Set `CASE` to a **new, private path on tmpfs** outside all checkouts; begin with `lima-12`. Provision the qualified product cache as `$CASE/out/.b2j-cache-v1`, **never** the development Gradle home. On a blocked prerequisite, do not invoke the product command.

```sh
set -eu
python3 -B integration/01/tests/crossings.py prepare --examples "$EXAMPLES" --case lima-12 --root "$CASE"
# OBS is the separate trusted observer directory built by the parent runbook.
# Supply pre-existing private originals in THIS case's out/.b2j-cache-v1, or STOP.
# Repeat every gate for every newly prepared root: the previous case's cache is not this case's.
mkdir -m 700 "$CASE/empty" &&
python3 -B integration/01/detached.py --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" -- probe &&
python3 -B integration/01/detached.py --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" --observer "$OBS" -- \
  observe org.bedrock2java.e01.adapter.HostEvidence probe &&
python3 -B integration/01/detached.py --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" --observer "$OBS" -- \
  observe org.bedrock2java.e01.adapter.PositiveGate /case/empty /case/out &&
python3 -B integration/01/detached.py --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" -- \
  launch convert --input /case/incoming --output /case/out/result --mode strict --offline &&
python3 -B integration/01/tests/crossings.py verify-product --examples "$EXAMPLES" \
  --jdk "$JAVA_HOME" --case lima-12 --root "$CASE"
```

The last operation checks **published bytes only**: all 15 independent hashes, 14 editable files and one inspected JAR, six exact versions, three reports, resource model/translation/icon, Java 25 class and compiled identifier/stack instruction operands via static `javap`. It does not run the mod, Minecraft, an installer, or a historical campaign. Record actual CLI exit separately. Only after Lima succeeds, exercise `ruby-16`, `ruby-5`, `azure-8`, `lima-3`, `novel-23`, `ordinary-other-aux`, `unicode`, and `glint-permissive` in **new** prepared roots, passing the matching case to both commands; use `--mode permissive` only for `glint-permissive`. A patched-receipt rejection or race fixture using a simulated backend remains a separate row, never a positive combined build.
