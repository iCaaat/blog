#!/usr/bin/env bash
# 启动 Blog 后端服务（systemd: blog-backend）
# 用法：./start.sh      普通用户会自动 sudo
set -euo pipefail

SERVICE="blog-backend"
APP_HOME="/opt/blog/backend"
JAR="$APP_HOME/app.jar"
HEALTH_URL="http://127.0.0.1:8082/actuator/health"
WAIT_SECONDS=60

[[ ${EUID} -eq 0 ]] || exec sudo -- "$0" "$@"

if [[ ! -f "$JAR" ]]; then
    echo "[错误] 找不到 $JAR，请先上传 jar" >&2
    exit 1
fi

if systemctl is-active --quiet "$SERVICE"; then
    echo "[跳过] $SERVICE 已在运行"
    exit 0
fi

echo "[启动] $SERVICE ..."
systemctl start "$SERVICE"

for ((i = 1; i <= WAIT_SECONDS; i++)); do
    if curl -fsS --max-time 2 "$HEALTH_URL" 2>/dev/null | grep -q '"UP"'; then
        echo "[成功] 服务已就绪，用时 ${i}s"
        exit 0
    fi
    sleep 1
done

echo "[失败] ${WAIT_SECONDS}s 内未就绪，最近日志：" >&2
journalctl -u "$SERVICE" -n 50 --no-pager >&2
exit 1
