#!/usr/bin/env bash
# 停止 Blog 后端服务（systemd: blog-backend）
# 用法：./stop.sh      普通用户会自动 sudo
set -euo pipefail

SERVICE="blog-backend"
WAIT_SECONDS=30

[[ ${EUID} -eq 0 ]] || exec sudo -- "$0" "$@"

if ! systemctl is-active --quiet "$SERVICE"; then
    echo "[跳过] $SERVICE 未在运行"
    exit 0
fi

echo "[停止] $SERVICE ..."
systemctl stop "$SERVICE"

for ((i = 1; i <= WAIT_SECONDS; i++)); do
    if ! systemctl is-active --quiet "$SERVICE"; then
        echo "[成功] 已停止，用时 ${i}s"
        exit 0
    fi
    sleep 1
done

echo "[强制] ${WAIT_SECONDS}s 未正常退出，发送 SIGKILL"
systemctl kill -s SIGKILL "$SERVICE" || true
sleep 2

if systemctl is-active --quiet "$SERVICE"; then
    echo "[错误] 仍处于运行状态，请检查 journalctl -u $SERVICE" >&2
    exit 1
fi
echo "[成功] 已强制停止"
