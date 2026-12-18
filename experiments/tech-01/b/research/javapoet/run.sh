#!/bin/sh
# Run with: sh research/javapoet/run.sh <verified local artifact> <new scratch directory>
set -eu
if [ "$#" -ne 2 ] || [ -z "${JAVA_HOME:-}" ]; then
    echo "Set JAVA_HOME to the section JDK; pass the JavaPoet JAR and a new scratch directory." >&2
    exit 64
fi
expected=5c3e67c253150147ddd553f5ec36c5bd2febbf6d49141f7dd5871df97c73eb21
digest=$(sha256sum < "$1")
if [ "${digest%% *}" != "$expected" ]; then
    echo "JavaPoet digest mismatch; not executing." >&2
    exit 2
fi
case $("$JAVA_HOME/bin/javac" -version) in
    'javac 25' | 'javac 25.'*) ;;
    *) echo "Require the section's verified full JDK 25." >&2; exit 2 ;;
esac
# mkdir without -p refuses to write over an existing destination.
mkdir -m 700 -- "$2"
out=$(cd -- "$2" && pwd)
artifact=$(realpath -- "$1")
here=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
mkdir -- "$out/probe-classes"
"$JAVA_HOME/bin/javac" --release 25 -encoding UTF-8 -Xlint:all -Werror -proc:none -cp "$artifact" \
    -d "$out/probe-classes" "$here/DescriptorProbe.java" \
    "$here/../../src/main/java/org/bedrock2java/tech01/b/domain/ItemPipeline.java"
"$JAVA_HOME/bin/java" -cp "$artifact:$out/probe-classes" org.bedrock2java.tech01.b.probe.DescriptorProbe "$out"
