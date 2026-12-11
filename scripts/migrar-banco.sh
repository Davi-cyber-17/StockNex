#!/usr/bin/env bash
# Migra os dados do banco anterior para o banco stocknex_componentes SEM apagar nada do banco antigo.
# Uso:   ./scripts/migrar-banco.sh NOME_DO_BANCO_ANTIGO [usuario] [host]
# Passos: 1) backup completo (.sql)  2) cria stocknex_componentes  3) copia os dados  4) confere a contagem de linhas.
# O banco antigo permanece intacto; apague-o só depois de validar o StockNex.
set -euo pipefail

ANTIGO="${1:?Informe o nome do banco antigo. Ex.: ./scripts/migrar-banco.sh nome_do_banco_antigo}"
USUARIO="${2:-root}"
HOST="${3:-localhost}"
NOVO="stocknex_componentes"
ARQUIVO="backup_${ANTIGO}_$(date +%Y%m%d_%H%M%S).sql"

if [ "$ANTIGO" = "$NOVO" ]; then echo "O banco antigo e o novo têm o mesmo nome; nada a migrar."; exit 0; fi

echo "1/4 Backup de '$ANTIGO' em $ARQUIVO (a senha do MySQL será solicitada)"
mysqldump -h "$HOST" -u "$USUARIO" -p --single-transaction --routines --triggers --default-character-set=utf8mb4 "$ANTIGO" > "$ARQUIVO"

echo "2/4 Criando o banco '$NOVO'"
mysql -h "$HOST" -u "$USUARIO" -p -e "CREATE DATABASE IF NOT EXISTS $NOVO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

echo "3/4 Copiando os dados para '$NOVO'"
mysql -h "$HOST" -u "$USUARIO" -p --default-character-set=utf8mb4 "$NOVO" < "$ARQUIVO"

echo "4/4 Conferindo a contagem de linhas por tabela (antigo x novo)"
CONSULTA="SELECT table_name, table_rows FROM information_schema.tables WHERE table_schema='%s' ORDER BY table_name;"
mysql -h "$HOST" -u "$USUARIO" -p -e "$(printf "$CONSULTA" "$ANTIGO")"
mysql -h "$HOST" -u "$USUARIO" -p -e "$(printf "$CONSULTA" "$NOVO")"
echo "Pronto. Backup guardado em $ARQUIVO. Valide o sistema antes de apagar o banco antigo."
