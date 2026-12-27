@echo off
rem Efface des clients, leurs comptes et leurs acces Keycloak, quel que soit leur solde.
rem Montre d'abord la liste, puis demande confirmation.
rem   nettoyer.cmd                     clients de demonstration (Mohammed, Amine, Yassine)
rem   nettoyer.cmd e-mail [e-mail...]  clients qui ont ces e-mails
rem A lancer apres "docker compose up -d --build", depuis n'importe quel dossier.
setlocal
chcp 65001 >nul
cd /d "%~dp0..\.."

docker compose exec -T postgres sh -s -- apercu %* < docker\nettoyage-demo\base.sh || goto erreur
docker compose exec -T keycloak bash -s -- apercu %* < docker\nettoyage-demo\keycloak.sh || goto erreur

echo.
echo Rien n'a encore ete efface. La suppression est DEFINITIVE.
set "REPONSE="
set /p "REPONSE=Tapez SUPPRIMER pour continuer, ou Entree pour annuler : "
if not "%REPONSE%"=="SUPPRIMER" (
  echo Annule : rien n'a ete efface.
  goto fin
)

docker compose exec -T keycloak bash -s -- supprimer %* < docker\nettoyage-demo\keycloak.sh || goto erreur
docker compose exec -T postgres sh -s -- supprimer %* < docker\nettoyage-demo\base.sh || goto erreur
echo Termine.
goto fin

:erreur
echo.
echo Arret sur une erreur. Verifiez que Docker Desktop et E-Bank sont demarres, puis relancez : ce script peut etre relance sans risque.

:fin
pause
