#!/bin/bash
set -e

# Caminho para a topologia
TOPOLOGY="volume/topologia_ProjetoCC.xml"

# Abrir Core GUI com a topologia
./core-gui --file "$TOPOLOGY" &

# Esperar um pouco para o Core iniciar
sleep 5

# Abrir terminais dentro do Core (substituir pelos comandos corretos)
gnome-terminal -- bash -c "java -jar volume/meu-projeto-1.0-SNAPSHOT-mothership.jar; exec bash"
gnome-terminal -- bash -c "java -jar volume/meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 10.0.10.1 CAMERA DRILL; exec bash"
