#!/usr/bin/env bash
# Démonstration 3.1 / 3.2 : P1 et P2 (qui partagent F2) demandent leurs fourchettes en même temps.
# Prérequis : le superviseur tourne sur le port 8086 (Kafka n'est pas nécessaire pour ce script).
# Sous Windows : lancer depuis Git Bash.
URL=${URL:-http://localhost:8086/superviseur}
TOURS=${1:-10}

for t in $(seq 1 "$TOURS"); do
  curl -s -X POST "$URL/philosophers/1/fourchettes" > /tmp/p1.txt & A=$!
  curl -s -X POST "$URL/philosophers/2/fourchettes" > /tmp/p2.txt & B=$!
  wait $A $B
  echo "Tour $t : P1=$(cat /tmp/p1.txt)  P2=$(cat /tmp/p2.txt)"
  curl -s -X POST "$URL/philosophers/1/liberer" > /dev/null
  curl -s -X POST "$URL/philosophers/2/liberer" > /dev/null
done

echo
echo "Etat final du superviseur :"
curl -s "$URL/etat"
echo
