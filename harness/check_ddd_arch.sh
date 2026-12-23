#!/usr/bin/env bash
# 门禁 4：DDD 四层分层架构 ArchUnit 约束测试 (RULE-DDD)
# Author: 贝恩聊架构 (itbeien.cn)
set -euo pipefail

ROOT="${1:-$(pwd)}"
BACKEND_DIR="$ROOT/project/backend"

if [ ! -f "$BACKEND_DIR/pom.xml" ]; then
  echo "  (跳过 ArchUnit 校验：project/backend/pom.xml 尚未创建)"
  exit 0
fi

cd "$BACKEND_DIR"
MVN_BIN="$(command -v mvn || echo /Users/tongbiao/apache-maven-3.9.16/bin/mvn)"
"$MVN_BIN" -q test -Dtest="*ArchitectureTest" -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false
echo "DDD ArchUnit 架构约束测试通过。"
