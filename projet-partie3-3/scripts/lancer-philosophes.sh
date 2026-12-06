#!/usr/bin/env bash
# Partie 3.3 : compile puis lance les 5 philosophes en arriere-plan (Mac / Linux / Git Bash).
# A lancer depuis le dossier projet-partie3-3 : bash scripts/lancer-philosophes.sh
# Traces : logs/p1.log ... logs/p5.log   Arret : bash scripts/arreter-philosophes.sh
cd "$(dirname "$0")/.." || exit 1
mkdir -p logs
(cd philosophe_service2 && sh ./mvnw -q package -DskipTests) || exit 1
for i in 1 2 3 4 5; do
  java -jar philosophe_service2/target/philosophe_service2-0.0.1-SNAPSHOT.jar \
       --philosopher.id=$i --server.port=808$i > logs/p$i.log 2>&1 &
  echo $! >> logs/pids
  echo "P$i lance sur le port 808$i (logs/p$i.log)"
done
