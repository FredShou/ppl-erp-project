#!/usr/bin/env bash
# ppl-erp-web 启动脚本
# 用法:
#   ./start.sh          启动开发服务器 (默认)
#   ./start.sh build    构建生产产物
#   ./start.sh preview  预览构建产物
set -euo pipefail

cd "$(dirname "$0")"

COMMAND="${1:-dev}"

if ! command -v npm >/dev/null 2>&1; then
  echo "[ppl-erp-web] 未找到 npm，请先安装 Node.js 20.19+ 或 22.12+" >&2
  exit 1
fi

# 依赖未安装时自动执行 npm ci
if [ ! -d node_modules ]; then
  echo "[ppl-erp-web] 未检测到 node_modules，正在安装依赖..."
  npm ci
fi

case "$COMMAND" in
  dev|build|preview)
    echo "[ppl-erp-web] 执行 npm run $COMMAND"
    npm run "$COMMAND"
    ;;
  *)
    echo "[ppl-erp-web] 未知命令: $COMMAND (支持 dev | build | preview)" >&2
    exit 1
    ;;
esac
