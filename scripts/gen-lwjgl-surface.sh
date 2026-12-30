#!/usr/bin/env bash
# 从 lwjgl-shim 的 jar 生成 docs/lwjgl-surface.md 的方法表（避免手抄漏项）。
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
JDK="${JDK:-/home/user/jdk/jdk-17.0.21.1+2}"
JAR="${JAR:-lwjgl-shim/build/shim/lwjgl-cube.jar}"
OUT="${1:-docs/lwjgl-surface.gen.md}"

classes=$("$JDK/bin/jar" tf "$JAR" | grep '\.class$' | sed 's#/#.#g; s#\.class$##' | sort)

{
  echo "<!-- 由 scripts/gen-lwjgl-surface.sh 自动生成；实现说明见 docs/lwjgl-surface.md -->"
  for c in $classes; do
    methods=$("$JDK/bin/javap" -cp "$JAR" "$c" 2>/dev/null | grep -E '^\s+public (static )?' | grep -v 'final' || true)
    [ -z "$methods" ] && continue
    echo
    echo "### \`$c\`"
    echo
    echo '```java'
    echo "$methods" | sed 's/^\s*//'
    echo '```'
  done
} > "$OUT"
echo "生成 $OUT：$(grep -c '^### ' "$OUT") 个类，$(grep -cE '^public ' "$OUT") 个公开方法"
