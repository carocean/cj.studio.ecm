#!/usr/bin/env bash
# Compile the exact public examples source; never run checkout output binaries.
set -euo pipefail
if (( $# != 7 )); then
    echo 'Usage: check-public-example.sh JDK8 GRADLE EXAMPLES_CHECKOUT CORELIB ULTIMATE LOG4J SNAKEYAML' >&2
    exit 2
fi
here="$(cd "$(dirname "$0")" && pwd)"
jdk=$(realpath "$1"); gradle=$(realpath "$2"); examples=$(realpath "$3")
shift 3
hash=f8c278cea864f41c98ddc800947c31402bea80a4
if [[ $(git -C "$examples" rev-parse --verify 'refs/tags/v1.0.1^{commit}' 2>/dev/null) != "$hash" ]]; then
    echo 'The local ECM Examples v1.0.1 tag must resolve to its published commit.' >&2
    exit 2
fi
export JAVA_HOME="$jdk"
"$jdk/bin/java" -version 2>&1 | grep 'version "1\.8\.' >/dev/null
"$gradle" --version | grep -Fx 'Gradle 6.9.4' >/dev/null
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir "$work"/{inputs,source,stage}
names=(cj.studio.ecm.corelib-2.4.1.jar cj.ultimate-2.4.1.jar log4j-1.2.17.jar snakeyaml-1.26.jar)
for index in "${!names[@]}"; do
    input=${1:?missing input JAR}; shift
    if [[ ! -f "$input" || ${input##*/} != "${names[index]}" ]]; then
        echo "Expected input JAR basename: ${names[index]}" >&2
        exit 2
    fi
    cp "$input" "$work/inputs/${names[index]}"
done
git -C "$examples" archive "$hash" | tar -xf - -C "$work/source"
cat >"$work/offline.gradle" <<'GRADLE'
gradle.projectsLoaded {
    allprojects {
        repositories {
            flatDir { dirs System.getenv('ECM_HELLO_LOCAL_INPUTS') }
        }
    }
}
GRADLE
export ECM_HELLO_LOCAL_INPUTS="$work/inputs"
unset ECM_EXAMPLES_PUBLISH_URL ECM_EXAMPLES_PUBLISH_USER ECM_EXAMPLES_PUBLISH_PASSWORD
chip=cj.netos.examples.helloworld.ecm
(
    cd "$work/source"
    "$gradle" --offline --no-daemon --configure-on-demand --max-workers=2 \
        --project-cache-dir "$work/project-cache" -I "$work/offline.gradle" \
        "-PhelloStage=$work/stage" ":$chip:release"
)
artifact="$chip-1.0.1.jar"
mapfile -t listed < <(find "$work/stage" -type f -printf '%f\n')
if (( ${#listed[@]} != 1 )) || [[ ${listed[0]} != "$artifact" ]]; then
    echo "Expected one staged v1.0.1 runtime chip: $artifact" >&2
    exit 1
fi
cmp "$work/source/$chip/build/libs/$artifact" "$work/stage/$artifact"
echo "Examples source: $hash (v1.0.1)"
sha256sum "$work/stage/$artifact"
bash "$here/check.sh" "$jdk" "$work/inputs/snakeyaml-1.26.jar" "$work/stage/$artifact"
