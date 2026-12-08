#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
jar=$(realpath "${1:?Supply the optimized JAR}")
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$javac" --release 21 -cp "$jar" -d "$tmp" "$root/tests/LightIndexBench.java"
for prune in false true; do
  echo "Vector group pruning: $prune"
  "$java" --add-modules jdk.incubator.vector -Dgg2.dynamiclights.vectorQueries=true -Dgg2.dynamiclights.vectorPrune="$prune" -cp "$tmp:$jar" toni.sodiumdynamiclights.LightIndexBench
done
