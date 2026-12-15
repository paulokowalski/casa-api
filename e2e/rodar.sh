#!/usr/bin/env bash
set -euo pipefail

RAIZ=$(cd "$(dirname "$0")/.." && pwd)
ID=$(date +%s)-$$
REDE=casa-api-e2e-$ID
PG=casa-api-e2e-pg-$ID
MDB=casa-api-e2e-mdb-$ID
SENHA=e2e-$RANDOM$RANDOM
JAVA=$(grep -oPm1 '<java.version>\K[0-9]+' "$RAIZ/pom.xml" || echo 17)

limpar() {
  docker rm -f "$PG" "$MDB" >/dev/null 2>&1 || true
  docker network rm "$REDE" >/dev/null 2>&1 || true
}
trap limpar EXIT

esperar() {
  local d=$1; shift
  for _ in $(seq 1 90); do "$@" >/dev/null 2>&1 && return 0; sleep 1; done
  echo "E2E: $d não ficou pronto em 90 s" >&2
  return 1
}

echo "E2E: subindo PostgreSQL e MariaDB de teste..."
docker network create "$REDE" >/dev/null
docker run -d --name "$PG" --network "$REDE" -e POSTGRES_PASSWORD="$SENHA" -e POSTGRES_DB=casa \
  --tmpfs /var/lib/postgresql postgres:18 >/dev/null
docker run -d --name "$MDB" --network "$REDE" -e MARIADB_ROOT_PASSWORD="$SENHA" -e MARIADB_DATABASE=casa_monitor \
  -e MARIADB_USER=casa_monitor -e MARIADB_PASSWORD="$SENHA" --tmpfs /var/lib/mysql mariadb:11.8 >/dev/null

esperar "PostgreSQL" docker exec "$PG" pg_isready -U postgres -d casa -h 127.0.0.1
esperar "PostgreSQL" docker exec "$PG" psql -U postgres -d casa -h 127.0.0.1 -tAc 'select 1'
for f in estrutura.sql dados.sql; do
  docker exec -i "$PG" psql -q -U postgres -d casa -h 127.0.0.1 -v ON_ERROR_STOP=1 \
    < "$RAIZ/src/test/resources/e2e/$f" >/dev/null
done
echo "E2E: conferindo o diagnóstico do banco (banco/diagnostico.sql) contra a estrutura..."
docker exec -i "$PG" psql -q -U postgres -d casa -h 127.0.0.1 -v ON_ERROR_STOP=1 \
  < "$RAIZ/banco/diagnostico.sql" >/dev/null
echo "E2E: admin de teste com senha sorteada nesta rodada (nenhuma senha nem hash fica no git)..."
SENHA_ADMIN="admin-$SENHA"
docker exec -i "$PG" psql -q -U postgres -d casa -h 127.0.0.1 -v ON_ERROR_STOP=1 -v senha="$SENHA_ADMIN" >/dev/null <<'SQL'
CREATE EXTENSION IF NOT EXISTS pgcrypto;
UPDATE public.pessoa SET senha_hash = crypt(:'senha', gen_salt('bf', 10)) WHERE email = 'admin@e2e.local';
DROP EXTENSION pgcrypto;
SQL
echo "E2E: a API sobe com o usuário casa_app (V16), para conferir que as permissões dele bastam..."
docker exec -i "$PG" psql -q -U postgres -d casa -h 127.0.0.1 -v ON_ERROR_STOP=1 \
  -c "ALTER ROLE casa_app PASSWORD '$SENHA'" >/dev/null
esperar "MariaDB" docker exec "$MDB" mariadb -ucasa_monitor -p"$SENHA" casa_monitor -e 'select 1'
echo "E2E: histórico do Home Assistant de teste (esquema do recorder, dados fictícios), lido pelo usuário casa_ha só com SELECT..."
docker exec -i "$MDB" mariadb -uroot -p"$SENHA" -e "
  CREATE DATABASE homeassistant_e2e CHARACTER SET utf8mb4;
  CREATE USER 'casa_ha'@'%' IDENTIFIED BY '$SENHA';
  GRANT SELECT ON homeassistant_e2e.* TO 'casa_ha'@'%';" >/dev/null
docker exec -i "$MDB" mariadb -uroot -p"$SENHA" homeassistant_e2e \
  < "$RAIZ/src/test/resources/e2e/home-assistant.sql" >/dev/null

echo "E2E: rodando os testes (a API sobe inteira, ligada aos bancos de teste)..."
docker run --rm --network "$REDE" -v casa-m2:/root/.m2 -v "$RAIZ:/app" -w /app \
  -e E2E=1 \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://$PG:5432/casa" -e SPRING_DATASOURCE_USERNAME=casa_app \
  -e SPRING_DATASOURCE_PASSWORD="$SENHA" \
  -e MONITOR_DATASOURCE_URL="jdbc:mariadb://$MDB:3306/casa_monitor" -e MONITOR_DATASOURCE_USERNAME=casa_monitor \
  -e MONITOR_DATASOURCE_PASSWORD="$SENHA" \
  -e HA_E2E_URL="jdbc:mariadb://$MDB:3306/homeassistant_e2e" -e HA_E2E_USERNAME=casa_ha -e HA_E2E_PASSWORD="$SENHA" \
  -e HA_DATASOURCE_URL="jdbc:mariadb://$MDB:3306/homeassistant_e2e" -e HA_DATASOURCE_USERNAME=casa_ha \
  -e HA_DATASOURCE_PASSWORD="$SENHA" \
  -e HA_SENSOR_ENERGIA=sensor.energia_teste -e HA_SENSOR_POTENCIA=sensor.potencia_teste \
  -e JWT_SECRET="e2e-segredo-do-jwt-com-mais-de-32-caracteres-$SENHA" \
  -e E2E_EMAIL=admin@e2e.local -e E2E_SENHA="$SENHA_ADMIN" \
  -e API_KEY="chave-e2e-$SENHA" \
  -e CRESCIMENTO_FOTOS_DIRETORIO=/tmp/fotos-e2e \
  "maven:3.9-eclipse-temurin-$JAVA" sh -c \
  'mkdir -p /tmp/fotos-e2e && touch /tmp/fotos-e2e/.armazenamento-crescimento &&
   mvn -B -ntp test -Dtest=CasaApiE2ETest,HistoricoHomeAssistantE2ETest -Dsurefire.failIfNoSpecifiedTests=false'
echo "E2E: ok"
