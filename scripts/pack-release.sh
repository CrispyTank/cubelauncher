#!/usr/bin/env bash
# CubeLauncher 发布打包：把 build/ 下的 jar 与 APK 装配成 dist/<版本>/ 与单文件包。
# 前置：scripts/build.sh all 已跑过（jar + apk 都在）。
#
#   scripts/pack-release.sh 1.4.0
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
VERSION="${1:-1.4.0}"
JDK="${JDK:-/home/user/jdk/jdk-17.0.21.1+2}"
PACK="$ROOT/build/pack"
OUT="$ROOT/dist/CubeLauncher-$VERSION"
APK="$ROOT/android/app/build/outputs/apk/debug/app-debug.apk"

[ -f "$ROOT/build/CubeLauncher.jar" ] || { echo "缺 build/CubeLauncher.jar，先跑 scripts/build.sh desktop"; exit 1; }
[ -f "$APK" ] || { echo "缺 APK，先跑 scripts/build.sh android"; exit 1; }

echo "== 组装 dist/CubeLauncher-$VERSION =="
rm -rf "$OUT"
mkdir -p "$OUT/images"
cp "$ROOT/build/CubeLauncher.jar" "$ROOT/build/CubeLauncherCLI.jar" "$OUT/"
cp "$APK" "$OUT/CubeLauncher-$VERSION-android.apk"
cp "$ROOT/docs/README.md" "$OUT/README.md"
cp "$ROOT/docs/LICENSE" "$OUT/LICENSE"
cp "$ROOT/docs/THIRD_PARTY_NOTICES.md" "$OUT/THIRD_PARTY_NOTICES.md"
cp "$ROOT/docs/安全评估.md" "$OUT/安全评估.md"
cp "$ROOT/docs/手机运行层.md" "$OUT/手机运行层.md"
cp "$ROOT/docs/images/"*.png "$OUT/images/" 2>/dev/null || true
cp "$ROOT/assets/logo.png" "$OUT/logo.png"
cp "$ROOT/assets/minecraft-versions.csv" "$OUT/" 2>/dev/null || true
cat > "$OUT/launch.sh" <<'EOF'
#!/bin/sh
cd "$(dirname "$0")" || exit 1
if command -v java >/dev/null 2>&1; then
  exec java -jar CubeLauncher.jar "$@"
fi
echo "未找到 java，请安装 Java 17+（https://adoptium.net/）"
exit 1
EOF
chmod +x "$OUT/launch.sh"
cat > "$OUT/启动.bat" <<'EOF'
@echo off
setlocal
cd /d "%~dp0"
where javaw >nul 2>nul
if errorlevel 1 (
  echo 未检测到 Java。请安装 Java 17 或更高版本（https://adoptium.net/）。
  pause
  exit /b 1
)
start "" javaw -jar "%~dp0CubeLauncher.jar" %*
EOF

echo "== Windows exe（launch4j）=="
mkdir -p "$PACK/win"
cp "$ROOT/build/CubeLauncher.jar" "$PACK/win/"
sed -e "s#<fileVersion>.*</fileVersion>#<fileVersion>$VERSION.0</fileVersion>#" \
    -e "s#<txtFileVersion>.*</txtFileVersion>#<txtFileVersion>$VERSION</txtFileVersion>#" \
    -e "s#<productVersion>.*</productVersion>#<productVersion>$VERSION.0</productVersion>#" \
    -e "s#<txtProductVersion>.*</txtProductVersion>#<txtProductVersion>$VERSION</txtProductVersion>#" \
    -e "s#<outfile>.*</outfile>#<outfile>CubeLauncher.exe</outfile>#" \
    "$PACK/l4j.xml" > "$PACK/win/l4j.xml"
( cd "$PACK/win" && "$JDK/bin/java" -jar "$PACK/launch4j/launch4j.jar" l4j.xml >/dev/null )
cp "$PACK/win/CubeLauncher.exe" "$OUT/"
ls -l "$PACK/win/CubeLauncher.exe"

echo "== Windows 免安装包（exe + 自带 JRE17，与 1.3.0 同布局：顶层 CubeLauncher-$VERSION/）=="
rm -rf "$PACK/portable"
STAGE="$PACK/portable/CubeLauncher-$VERSION"
mkdir -p "$STAGE/images"
cp "$PACK/win/CubeLauncher.exe" "$PACK/win/CubeLauncher.jar" "$PACK/portable/" 2>/dev/null || true
rm -f "$PACK/portable/CubeLauncher.exe" "$PACK/portable/CubeLauncher.jar"
cp "$PACK/win/CubeLauncher.exe" "$PACK/win/CubeLauncher.jar" "$STAGE/"
cp "$ROOT/build/CubeLauncherCLI.jar" "$STAGE/"
cp "$ROOT/docs/LICENSE" "$ROOT/docs/THIRD_PARTY_NOTICES.md" "$ROOT/docs/安全评估.md" "$ROOT/docs/手机运行层.md" "$ROOT/docs/README.md" "$STAGE/"
cp "$ROOT/assets/logo.png" "$STAGE/"
cp "$ROOT/assets/minecraft-versions.csv" "$STAGE/" 2>/dev/null || true
cp "$ROOT/docs/images/"*.png "$STAGE/images/" 2>/dev/null || true
cp "$OUT/启动.bat" "$OUT/launch.sh" "$STAGE/"
unzip -q "$PACK/win-jre17.zip" -d "$PACK/portable-jre"
JR="$(find "$PACK/portable-jre" -maxdepth 1 -mindepth 1 -type d | head -1)"
[ -n "$JR" ] || { echo "win-jre17.zip 解压后没有目录"; exit 1; }
mv "$JR" "$STAGE/runtime"
rm -rf "$PACK/portable-jre"
# launch4j 在 exe 同级找 runtime/，这里 runtime 在顶层目录内，用 exe 的搜索路径兜不住时由 .bat 兜底
rm -f "$OUT/../CubeLauncher-$VERSION-windows-x64-portable.zip"
( cd "$PACK/portable" && zip -q -r "$OUT/../CubeLauncher-$VERSION-windows-x64-portable.zip" "CubeLauncher-$VERSION" )

echo "== Linux 自带运行时目录（复用 jpackage app-image，替换 jar）=="
if [ -d "$PACK/linux/CubeLauncher/lib/runtime" ]; then
  cp "$ROOT/build/CubeLauncher.jar" "$PACK/linux/CubeLauncher/CubeLauncher.jar"
  cp "$ROOT/build/CubeLauncher.jar" "$PACK/linux/CubeLauncher/lib/app/CubeLauncher.jar"
  rm -f "$PACK/linux-payload.tgz"
  ( cd "$PACK/linux" && tar czf "$PACK/linux-payload.tgz" CubeLauncher )
  # 用引号 heredoc（不做变量展开）+ __VERSION__ 占位，避免多层转义把 \$ 写进脚本
  cat > "$PACK/run-header.tpl" <<'HEADER'
#!/bin/bash
# CubeLauncher __VERSION__ — Linux x64 单文件启动包（自带 Java 17 运行时）
# 使用：chmod +x CubeLauncher-__VERSION__-linux-x64.run && ./CubeLauncher-__VERSION__-linux-x64.run
# 首次运行解压到 ${CUBELAUNCHER_HOME:-$HOME/.local/share/CubeLauncher-__VERSION__}，之后直接启动；
# 删除该目录即可彻底卸载。
set -e
SELF=$(readlink -f "$0")
DEST="${CUBELAUNCHER_HOME:-$HOME/.local/share/CubeLauncher-__VERSION__}"
BIN="$DEST/CubeLauncher/bin/CubeLauncher"
if [ ! -x "$BIN" ]; then
  echo "首次运行：解压到 $DEST ..."
  mkdir -p "$DEST"
  LINE=$(awk '/^__PAYLOAD_BELOW__$/ {print NR + 1; exit}' "$SELF")
  tail -n +"$LINE" "$SELF" | tar xz -C "$DEST"
  chmod +x "$BIN" 2>/dev/null || true
fi
exec "$BIN" "$@"
__PAYLOAD_BELOW__
HEADER
  sed "s/__VERSION__/$VERSION/g" "$PACK/run-header.tpl" > "$PACK/run-header-$VERSION.sh"
  cat "$PACK/run-header-$VERSION.sh" "$PACK/linux-payload.tgz" > "$OUT/../CubeLauncher-$VERSION-linux-x64.run"
  cp "$PACK/linux-payload.tgz" "$OUT/../CubeLauncher-$VERSION-linux-x64.tar.gz"
  chmod +x "$OUT/../CubeLauncher-$VERSION-linux-x64.run"
else
  echo "（跳过 Linux 单文件包：build/pack/linux 里没有 jpackage 运行时）"
fi

echo "== 源码包（git archive，仅 tracked 文件）=="
( cd "$ROOT" && git archive --format=zip --prefix="CubeLauncher-$VERSION/" -o "$ROOT/dist/CubeLauncher-$VERSION-src.zip" HEAD 2>/dev/null ) \
  || echo "（git 未提交，稍后用最终提交补 src.zip）"

echo "== SHA256SUMS =="
( cd "$OUT" && find . -maxdepth 1 -type f ! -name "SHA256SUMS.txt" -printf '%f\n' | sort | xargs sha256sum > SHA256SUMS.txt; cat SHA256SUMS.txt )
echo "完成：$OUT"
