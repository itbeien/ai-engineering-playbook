#!/usr/bin/env bash
# 门禁 5：领域业务契约与 P0 资金/安全/并发回归套件 (RULE-SEC-FIN)
# Author: 贝恩聊架构 (itbeien.cn)
set -euo pipefail

ROOT="${1:-$(pwd)}"
BACKEND_DIR="$ROOT/project/backend"

if [ ! -f "$BACKEND_DIR/pom.xml" ]; then
  echo "  (跳过领域契约校验：project/backend/pom.xml 尚未创建)"
  exit 0
fi

cd "$BACKEND_DIR"
MVN_BIN="$(command -v mvn || echo /Users/tongbiao/apache-maven-3.9.16/bin/mvn)"
"$MVN_BIN" -q test -Dtest="*DomainServiceTest,*StateMachineTest,*ContractTest,*RegressionTest" -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false
echo "领域业务契约与 P0 回归测试通过。"
