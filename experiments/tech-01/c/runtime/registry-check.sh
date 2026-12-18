#!/usr/bin/env bash
# Run only against reviewed, locally built mods and verified dependency paths.
set -euo pipefail
if [[ $# != 5 ]]; then
  echo "Usage: $0 PAYLOAD MOD_JAR FULL_CLASSPATH_FILE TEST_DEPS ABSENT_WORK" >&2; exit 2
fi
: "${JAVA_HOME:?Select the verified full JDK 25}"
here="$(cd -- "$(dirname -- "$0")" && pwd)"
payload="$(realpath -- "$1")"; mod="$(realpath -- "$2")"
cp="$(cat -- "$3")"; deps="$(realpath -- "$4")"
mkdir -m 700 -- "$5"; work="$(cd -- "$5" && pwd)"
mkdir -- "$work/classes"; cd -- "$work"
id="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$payload/item.json")"
stack="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["maxStackSize"])' "$payload/item.json")"
# Classes and resources are in the production JAR, not from a generated source directory.
"$JAVA_HOME/bin/javac" --release 25 -cp "$deps/*:$cp" -d classes "$here/RegistryTest.java"
"$JAVA_HOME/bin/java" -Xmx1200m -Djava.awt.headless=true \
  -Dprobe.id="$id" -Dprobe.stack="$stack" -Dfabric.side=client -Dfabric.addMods="$mod" \
  -cp "classes:$deps/*:$cp" org.junit.platform.console.ConsoleLauncher execute \
  --disable-ansi-colors --fail-if-no-tests --select-class org.bedrock2java.runtime.RegistryTest
