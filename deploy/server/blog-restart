#!/usr/bin/env bash
# 重启 Blog 后端服务（systemd: blog-backend）
# 服务器用法：sudo blog-restart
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

echo "[重启] $SERVICE ..."
if systemctl restart "$SERVICE"; then
    SECONDS=0
    while ((SECONDS < WAIT_SECONDS)); do
        remaining=$((WAIT_SECONDS - SECONDS))
        ((remaining > 0)) || break
        request_timeout=$((remaining < 2 ? remaining : 2))
        if systemctl is-active --quiet "$SERVICE" &&
            curl -fsS --noproxy '*' --max-time "$request_timeout" "$HEALTH_URL" 2>/dev/null |
                python3 -c 'import json, sys; sys.exit(json.load(sys.stdin).get("status") != "UP")' 2>/dev/null; then
            echo "[成功] 服务已就绪"
            exit 0
        fi
        if ((SECONDS < WAIT_SECONDS)); then sleep 1; fi
    done
    echo "[失败] 健康检查在 ${WAIT_SECONDS} 秒内未返回 UP" >&2
else
    echo "[失败] systemd 重启请求失败" >&2
fi

journalctl -u "$SERVICE" -n 80 --no-pager >&2
exit 1
