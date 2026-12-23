#!/usr/bin/env sh
# Sobe, derruba ou mostra os logs do ambiente local (API + PostgreSQL).
#
# Uso:
#   ./.tools/compose-local.sh up
#   ./.tools/compose-local.sh down
#   ./.tools/compose-local.sh logs
#   ./.tools/compose-local.sh ps

set -eu

ACTION="${1:-up}"

cd "$(dirname "$0")/.."

COMPOSE="docker compose --env-file config/values_dev.yaml --profile dev"

case "$ACTION" in
    up)    $COMPOSE up -d --build ;;
    build) $COMPOSE build ;;
    down)  $COMPOSE down ;;
    logs)  $COMPOSE logs -f --tail 200 ;;
    ps)    $COMPOSE ps ;;
    *)
        echo "Acao invalida: $ACTION (use up, build, down, logs ou ps)" >&2
        exit 1
        ;;
esac
