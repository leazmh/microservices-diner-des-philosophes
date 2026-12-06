#!/usr/bin/env bash
cd "$(dirname "$0")/.." || exit 1
[ -f logs/pids ] && kill $(cat logs/pids) 2>/dev/null; rm -f logs/pids; echo "philosophes arretes"
