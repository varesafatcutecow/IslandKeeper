#!/usr/bin/env bash
# 本地复现交付签名（v1.3）：先 gradle :app:assembleRelease，再运行本脚本。
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="${ANDROID_HOME:-/opt/android-sdk}/build-tools/36.1.0"
KS="$ROOT/signing/islandkeeper.jks"
UNSIGNED="$ROOT/app/build/outputs/apk/release/app-release-unsigned.apk"
OUT="$ROOT/../IslandKeeper-v1.3.apk"
test -f "$UNSIGNED" || { echo "未找到 unsigned APK，请先执行 gradle :app:assembleRelease"; exit 1; }
"$BT/zipalign" -p -f 4 "$UNSIGNED" /tmp/islandkeeper-aligned.apk
: "${IK_KS_PASS:?请先设置环境变量 IK_KS_PASS（签名密码），例如：export IK_KS_PASS='你的密码'}"
"$BT/apksigner" sign \
  --ks "$KS" --ks-key-alias islandkeeper \
  --ks-pass pass:"$IK_KS_PASS" --key-pass pass:"$IK_KS_PASS" \
  --min-sdk-version 31 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT" /tmp/islandkeeper-aligned.apk
"$BT/apksigner" verify --min-sdk-version 31 "$OUT"
echo "已生成：$OUT"
