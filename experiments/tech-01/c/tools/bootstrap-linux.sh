#!/usr/bin/env bash
# Private, user-selected fresh cache; no sudo, profile edits, global installs or license prompts.
set -euo pipefail
if [[ $# != 1 || -e "$1" || -L "$1" ]]; then
    echo "Usage: $0 NEW_DIRECTORY (Linux x86_64 only)" >&2; exit 2
fi
[[ "$(uname -s)/$(uname -m)" == Linux/x86_64 ]] || { echo 'Unsupported host.' >&2; exit 2; }
umask 077
mkdir -- "$1"
cd -- "$1"
curl --fail --proto '=https' --proto-redir '=https' --location --retry 2 \
  -o temurin.tar.gz \
  'https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_linux_hotspot_25.0.5.1_2.tar.gz'
echo '760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0  temurin.tar.gz' | sha256sum -c -
mkdir jdk gradle-home
tar --extract --gzip --file temurin.tar.gz --directory jdk --strip-components 1 --no-same-owner
./jdk/bin/java -version
./jdk/bin/javac -version
printf 'Set JAVA_HOME=%q, prepend "$JAVA_HOME/bin" to PATH, and set GRADLE_USER_HOME=%q.\n' \
  "$PWD/jdk" "$PWD/gradle-home"
