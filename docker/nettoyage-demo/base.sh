#!/bin/sh
# Efface des clients dans PostgreSQL. Exécuté dans le conteneur postgres par nettoyer.cmd.
#   base.sh apercu [e-mail...]     : affiche ce qui serait effacé, sans rien modifier
#   base.sh supprimer [e-mail...]  : efface
# Avec des e-mails : les clients qui ont exactement ces e-mails.
# Sans e-mail : les clients de démonstration, reconnus à leur numéro, leur nom ET leur e-mail.
set -eu
export PGUSER="${POSTGRES_USER:-ebank}"

sql() { # base, puis options psql (stdin fermé : ce script est lui-même lu sur stdin)
  db="$1"; shift
  psql -X -q -v ON_ERROR_STOP=1 -d "$db" "$@" </dev/null
}

MODE="${1:-}"
[ "$MODE" = "apercu" ] || [ "$MODE" = "supprimer" ] || { echo "Usage : base.sh apercu|supprimer [e-mail...]"; exit 2; }
shift

if [ $# -gt 0 ]; then
  LIST=""
  for email in "$@"; do
    case "$email" in
      *[!A-Za-z0-9@._+-]*|"") echo "E-mail refusé : $email"; exit 2 ;;
    esac
    LIST="$LIST${LIST:+,}lower('$email')"
  done
  CIBLE="lower(email) IN ($LIST)"
else
  CIBLE="(id, name, email) IN ((1,'Mohammed','Mohammed@gmail.com'), (2,'Amine','Amine@gmail.com'), (3,'Yassine','Yassine@gmail.com'))"
fi
IDS=$(sql customer_db -tAc "SELECT coalesce(string_agg(id::text, ',' ORDER BY id), '') FROM customer WHERE $CIBLE")

if [ -z "$IDS" ]; then
  echo "Base : aucun client à effacer."
  exit 0
fi

if [ "$MODE" = "apercu" ]; then
  echo "== Clients à effacer =="
  sql customer_db -c "SELECT id AS \"n°\", name AS nom, email AS \"e-mail\" FROM customer WHERE id IN ($IDS) ORDER BY id"
  echo "== TOUS leurs comptes, y compris ceux ouverts après coup, avec leurs opérations =="
  sql ebank_db -c "SELECT a.customer_id AS \"client n°\", a.id AS compte, a.type, a.balance AS solde, a.created_at::date AS \"ouvert le\",
      (SELECT count(*) FROM account_operation o WHERE o.account_id = a.id) AS \"opérations\"
    FROM bank_account a WHERE a.customer_id IN ($IDS) ORDER BY a.customer_id, a.created_at"
  echo "== Conservé : vos autres clients =="
  sql customer_db -c "SELECT id AS \"n°\", name AS nom, email AS \"e-mail\" FROM customer WHERE id NOT IN ($IDS) ORDER BY id"
  echo "Conservé : l'historique de $(sql credit_db -tAc "SELECT count(*) FROM credit_request WHERE customer_id IN ($IDS)") demande(s) de crédit de ces clients, dont $(sql credit_db -tAc "SELECT count(*) FROM credit_request WHERE customer_id IN ($IDS) AND status = 'PENDING'") en attente."
  exit 0
fi

# La fiche client en dernier : après une panne au milieu, il suffit de relancer
sql ebank_db -1 \
  -c "DELETE FROM account_operation WHERE account_id IN (SELECT id FROM bank_account WHERE customer_id IN ($IDS))" \
  -c "DELETE FROM bank_account WHERE customer_id IN ($IDS)"
sql credit_db -1 \
  -c "DELETE FROM telegram_link WHERE customer_id IN ($IDS)" \
  -c "DELETE FROM telegram_link_code WHERE customer_id IN ($IDS)"
sql customer_db -c "DELETE FROM customer WHERE id IN ($IDS)"
echo "Base : clients n° $IDS effacés, avec leurs comptes, leurs opérations et leur liaison Telegram."
