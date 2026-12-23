# Imagem do PostgreSQL usada pelo compose.
# O SQL de inicializacao e copiado para dentro da imagem porque, quando o compose roda a
# partir do container do Jenkins (via socket do Docker), um bind mount de ./config/init
# seria resolvido no host, onde esse caminho nao existe.
FROM postgres:18-alpine

COPY .tools/postgres/init/ /docker-entrypoint-initdb.d/
