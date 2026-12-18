#!/usr/bin/env bash
# 停止 Blog 后端服务（systemd: blog-backend）
# 服务器用法：sudo blog-stop
set -euo pipefail

SERVICE="blog-backend"

[[ ${EUID} -eq 0 ]] || exec sudo -- "$0" "$@"

echo "[停止] $SERVICE ..."
if systemctl stop "$SERVICE"; then
    if state=$(systemctl show "$SERVICE" -p ActiveState --value) &&
        pid=$(systemctl show "$SERVICE" -p MainPID --value) &&
        [[ $state == inactive && $pid == 0 ]]; then
        echo "[成功] 服务已停止"
        exit 0
    fi
    echo "[失败] 未能确认服务已停止（ActiveState=${state:-未知}，MainPID=${pid:-未知}）" >&2
else
    echo "[失败] systemd 停止请求失败" >&2
fi

journalctl -u "$SERVICE" -n 50 --no-pager >&2
exit 1
