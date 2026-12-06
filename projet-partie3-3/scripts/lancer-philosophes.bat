@echo off
REM Partie 3.3 : compile puis lance les 5 philosophes, chacun dans sa propre fenetre.
REM A lancer depuis le dossier projet-partie3-3 : scripts\lancer-philosophes.bat
REM (Kafka et le moniteur doivent etre demarres avant si on veut le moniteur.)
cd /d "%~dp0..\philosophe_service2"
call mvnw.cmd -q package -DskipTests
for %%i in (1 2 3 4 5) do (
  start "Philosophe %%i" java -jar target\philosophe_service2-0.0.1-SNAPSHOT.jar --philosopher.id=%%i --server.port=808%%i
)
echo 5 philosophes lances (ports 8081 a 8085). Fermer leurs fenetres pour les arreter.
