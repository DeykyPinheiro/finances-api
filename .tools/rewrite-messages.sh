#!/usr/bin/env sh
# Filtro de mensagem do git filter-branch: troca a mensagem de cada commit por uma
# unica linha, conforme .tools/commit-messages.txt (hash curto|mensagem).
#
# Uso: git filter-branch -f --msg-filter 'sh /caminho/absoluto/.tools/rewrite-messages.sh' -- --branches
#
# O filter-branch executa o filtro em um diretorio temporario, por isso os caminhos
# sao resolvidos a partir da localizacao deste script.

set -eu

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
MAP="${SCRIPT_DIR}/commit-messages.txt"
SHORT="$(printf '%s' "$GIT_COMMIT" | cut -c1-7)"

LINE="$(grep "^${SHORT}|" "$MAP" | head -n 1 | cut -d'|' -f2- || true)"

# Consome a mensagem original para o filter-branch nao reclamar do stdin.
cat > /dev/null

if [ -z "$LINE" ]; then
    printf 'chore: atualiza projeto\n'
else
    printf '%s\n' "$LINE"
fi
