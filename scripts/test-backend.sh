#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

docker_cmd=(docker)
if [[ -n ${KADY_TEST_DOCKER_HOST:-} ]]; then
  docker_cmd+=(--host "$KADY_TEST_DOCKER_HOST")
fi

# O teste Java confere o endereço e a porta do próprio servidor PostgreSQL.
port=$(python3 - <<'PYTHON'
import socket
with socket.socket() as listener:
    listener.bind(("127.0.0.1", 0))
    print(listener.getsockname()[1])
PYTHON
)
postgres=$("${docker_cmd[@]}" run --detach \
  --network host \
  --env POSTGRES_USER=versao_test \
  --env POSTGRES_DB=app_treino_versao_teste \
  --env POSTGRES_HOST_AUTH_METHOD=trust \
  postgres:17 -c listen_addresses=127.0.0.1 -p "$port")
trap '"${docker_cmd[@]}" rm -f "$postgres" >/dev/null' EXIT

for ((attempt = 0; attempt < 60; attempt++)); do
  if "${docker_cmd[@]}" exec "$postgres" pg_isready -h 127.0.0.1 -p "$port" -U versao_test -d app_treino_versao_teste >/dev/null; then
    break
  fi
  sleep 1
done
"${docker_cmd[@]}" exec "$postgres" pg_isready -h 127.0.0.1 -p "$port" -U versao_test -d app_treino_versao_teste
APP_TREINO_TEST_PG_PORT="$port" mvn -B "$@" clean verify

# Um segundo banco vazio verifica a inicialização V1–V6 e a API pela rede.
"${docker_cmd[@]}" exec "$postgres" createdb -p "$port" -U versao_test app_treino_http_teste
log=$(mktemp)
midias_dir=$(mktemp -d)
backend_pid=
email_pid=
email_port_file=$(mktemp)
cleanup() {
  if [[ -n $backend_pid ]]; then
    kill "$backend_pid" 2>/dev/null || true
    wait "$backend_pid" 2>/dev/null || true
  fi
  if [[ -n $email_pid ]]; then
    kill "$email_pid" 2>/dev/null || true
    wait "$email_pid" 2>/dev/null || true
  fi
  rm -f "$log" "$email_port_file"
  rm -rf "$midias_dir"
  "${docker_cmd[@]}" rm -f "$postgres" >/dev/null
}
trap cleanup EXIT
python3 scripts/test-email-simulado.py "$email_port_file" &
email_pid=$!
for ((attempt = 0; attempt < 40; attempt++)); do
  [[ -s "$email_port_file" ]] && break
  kill -0 "$email_pid"
  sleep .1
done
export KADY_TEST_EMAIL_PORT
KADY_TEST_EMAIL_PORT=$(cat "$email_port_file")
[[ "$KADY_TEST_EMAIL_PORT" =~ ^[0-9]+$ ]]

env -i PATH="$PATH" \
  DB_URL="jdbc:postgresql://127.0.0.1:$port/app_treino_http_teste?sslmode=disable" \
  DB_USERNAME=versao_test DB_PASSWORD='' JWT_SECRET="$(openssl rand -base64 48)" \
  APP_CONTAS_EMAIL_PROVEDOR=simulado APP_CONTAS_EMAIL_ORIGEM="http://127.0.0.1:$KADY_TEST_EMAIL_PORT" \
  APP_CONTAS_EMAIL_SIMULADOR="http://127.0.0.1:$KADY_TEST_EMAIL_PORT/emails" \
  APP_CORS_ALLOWED_ORIGINS=http://127.0.0.1 \
  APP_MEDIA_STORAGE=local APP_MEDIA_LOCAL_DIRECTORY="$midias_dir" \
  java -jar target/app-treino-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=0 \
  >"$log" 2>&1 &
backend_pid=$!

backend_port=
for ((attempt = 0; attempt < 60; attempt++)); do
  backend_port=$(sed -nE 's/.*Tomcat started on port ([0-9]+).*/\1/p' "$log")
  if [[ $backend_port =~ ^[0-9]+$ ]] && curl --silent --fail --max-time 1 "http://127.0.0.1:$backend_port/" >/dev/null; then
    break
  fi
  if ! kill -0 "$backend_pid" 2>/dev/null; then
    break
  fi
  sleep 1
done
if [[ ! $backend_port =~ ^[0-9]+$ ]] || ! curl --silent --fail --max-time 2 "http://127.0.0.1:$backend_port/" >/dev/null; then
  echo 'A API local não ficou disponível após iniciar o JAR.' >&2
  exit 1
fi

"${docker_cmd[@]}" exec -i "$postgres" psql -p "$port" -X -v ON_ERROR_STOP=1 -U versao_test -d app_treino_http_teste <<'SQL'
CREATE EXTENSION pgcrypto;
INSERT INTO usuarios (nome, email, senha, tipo)
VALUES ('Admin CI', 'admin@example.test', crypt('senha-ficticia-ci', gen_salt('bf')), 'ADMIN');
SQL
python3 scripts/test-api.py "$backend_port"

if [[ ${KADY_TEST_BROWSER:-0} == 1 ]]; then
  (
    cd frontend
    node tests/midias-real.mjs "$backend_port"
    node tests/admin-real.mjs "$backend_port"
    for perfil in aluno personal fichas catalogo vinculos; do
      arquivo="tests/${perfil}-real.mjs"
      if [[ -f $arquivo ]]; then node "$arquivo" "$backend_port"; fi
    done
  )
fi
