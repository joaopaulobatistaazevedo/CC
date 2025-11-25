#!/bin/bash
set -e  # sai se houver erro

echo "Preparando o projeto CC + CORE..."

# 1. Compilar Java (cc_java)
echo "Compilando Java..."
cd cc_java
mvn clean package
cd ..

# 2. Criar pasta de volume se não existir
VOLUME_DIR=CORE/volume
echo "Criando pasta de volume se não existir..."
mkdir -p "$VOLUME_DIR"

# 3. Copiar JARs para o volume
echo "Copiando JARs para o volume..."
cp cc_java/target/*.jar "$VOLUME_DIR/"

# 4. Docker: parar containers existentes e rebuild
echo "Parando containers existentes (se houver)..."
cd CORE
docker compose down 2>/dev/null || true

echo "Construindo imagem Docker CORE com Java..."
docker compose build

cd ..

echo "Setup concluído!"
echo "Agora podes correr: cd CORE && ./core-gui"