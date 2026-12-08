#!/bin/sh
set -eu

ACAO=${1:-migrate}
PASTAS=${PASTAS:-"migration:19 crescimento:8 passagens:2 precos:1"}

flyway_da_pasta() {
  pasta=$1; shift
  flyway -locations="filesystem:/flyway/migracoes/$pasta" -table="flyway_$pasta" \
    -defaultSchema=public -schemas=public -createSchemas=false -cleanDisabled=true \
    -validateMigrationNaming=true -outOfOrder=false -connectRetries=3 \
    -postgresql.transactional.lock=false "$@"
}

case "$ACAO" in
  migrate | info | validate) ;;
  repair) echo "Tirando do histórico as migrations que falharam (as que deram certo continuam)" ;;
  baseline) echo "Marcando cada pasta como já aplicada até a versão em que estava antes do Flyway (só na primeira vez)" ;;
  *) echo "Uso: migrar [migrate|info|validate|repair|baseline]" >&2; exit 2 ;;
esac

for item in $PASTAS; do
  pasta=${item%%:*}
  versao=${item#*:}
  echo "== $pasta"
  if [ "$ACAO" = baseline ]; then
    flyway_da_pasta "$pasta" -baselineVersion="$versao" -baselineDescription="aplicadas à mão antes do Flyway" baseline
  else
    flyway_da_pasta "$pasta" "$ACAO"
  fi
done
