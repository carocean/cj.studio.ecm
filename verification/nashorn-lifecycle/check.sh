#!/usr/bin/env bash
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
repo="$(git -C "$here" rev-parse --show-toplevel)"
jdk="$(realpath "${1:?pass JDK 8 home}")"
yaml="$(realpath "${2:?pass SnakeYAML 1.26 JAR}")"
example="$(realpath "${3:?pass a compiled compatible ECM Hello World chip}")"
"$jdk/bin/java" -version 2>&1 | grep 'version "1\.8\.' >/dev/null
temp="$(mktemp -d)"
trap 'rm -rf -- "$temp"' EXIT
core="$repo/cj.studio.ecm.corelib"
cp="$temp/classes:$core/libs/log4j-1.2.17.jar:$yaml:$core/lib/*"
mkdir "$temp/classes"
find "$repo/cj.ultimate/src" "$core/src" -name '*.java' >"$temp/sources"
"$jdk/bin/javac" -encoding UTF-8 -cp "$cp" -d "$temp/classes" @"$temp/sources" "$here/LifecycleCheck.java"
# The chip may unpack a local JSS module. Keep all writes outside its source directory.
cp "$example" "$temp/example.jar"
(cd "$temp" && "$jdk/bin/java" -cp "$cp:$core/src" LifecycleCheck "$temp/example.jar")
