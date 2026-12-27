#!/bin/bash
# Efface des accès de connexion dans Keycloak. Exécuté dans le conteneur keycloak par nettoyer.cmd.
#   keycloak.sh apercu|supprimer [e-mail...]
# Avec des e-mails : les accès CLIENT (rattachés à un numéro de client) qui ont exactement ces e-mails.
# Sans e-mail : les accès de démonstration, reconnus à l'identifiant, à l'e-mail ET au numéro de client.
# "admin" et "conseiller", qui n'ont pas de numéro de client, ne sont jamais touchés.
set -eu
MODE="${1:-}"
[[ "$MODE" == apercu || "$MODE" == supprimer ]] || { echo "Usage : keycloak.sh apercu|supprimer [e-mail...]"; exit 2; }
shift

# stdin fermé : ce script est lui-même lu sur stdin
kc() { "${KCADM:-/opt/keycloak/bin/kcadm.sh}" "$@" --config /tmp/nettoyage-kcadm.config </dev/null; }

kc config credentials --server "${KC_LOCAL_URL:-http://localhost:8080}" --realm master \
  --user "$KC_BOOTSTRAP_ADMIN_USERNAME" --password "$KC_BOOTSTRAP_ADMIN_PASSWORD" 2>/dev/null \
  || { echo "Connexion à Keycloak refusée : vérifiez KEYCLOAK_ADMIN et KEYCLOAK_ADMIN_PASSWORD dans .env"; exit 1; }

# Une cible = e-mail:identifiant attendu:numéro de client attendu (vides : tous acceptés)
if [[ $# -gt 0 ]]; then
  targets=()
  for email in "$@"; do
    [[ "$email" =~ ^[A-Za-z0-9@._+-]+$ ]] || { echo "E-mail refusé : $email"; exit 2; }
    targets+=("${email,,}::")
  done
else
  targets=(mohammed@gmail.com:mohammed:1 amine@gmail.com:amine:2 yassine@gmail.com:yassine:3)
fi

echo "== Accès Keycloak à effacer =="
found=0
for target in "${targets[@]}"; do
  IFS=: read -r email username customer <<< "$target"
  id=$(kc get users -r ebank -q "email=$email" -q exact=true --fields id --format csv --noquotes)
  [[ -n "$id" ]] || continue
  user=$(kc get "users/$id" -r ebank)
  customer_re="\"customerId\" *: *\[ *\"${customer:-[0-9]+}\" *\]"
  username_re="\"username\" *: *\"${username:-[^\"]+}\""
  if [[ ! "$user" =~ $customer_re || ! "$user" =~ $username_re ]]; then
    echo "  $email : conservé (ce n'est pas l'accès attendu)"
    continue
  fi
  found=1
  if [[ "$MODE" == supprimer ]]; then
    kc delete "users/$id" -r ebank
    echo "  $email : effacé"
  else
    echo "  $email : à effacer"
  fi
done
[[ $found == 1 ]] || echo "  aucun à effacer"
