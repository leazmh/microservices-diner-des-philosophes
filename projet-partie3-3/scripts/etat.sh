#!/usr/bin/env bash
# Affiche l'etat du protocole de chaque philosophe
for i in 1 2 3 4 5; do curl -s "http://localhost:808$i/protocole/etat"; echo; done
