#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
JAVA_DIR="$SCRIPT_DIR/cc_java"
CORE_DIR="$SCRIPT_DIR/CORE"
VOLUME_DIR="$CORE_DIR/volume"
TOPOLOGY_FILE="$VOLUME_DIR/topologia_ProjetoCC.xml"

echo "=========================================="
echo "     🚀 RUN PROJECT – Projeto CC + CORE"
echo "=========================================="
echo ""

#
# 1. Compilar projeto Java
#
echo "[1/4] Compilando Java..."
if [ -d "$JAVA_DIR" ]; then
    cd "$JAVA_DIR"
    mvn -q clean package
    echo "✓ Java compilado"
else
    echo "❌ Diretório cc_java não existe!"
    exit 1
fi
echo ""

#
# 2. Preparar volume do CORE
#
echo "[2/4] Preparando volume..."
mkdir -p "$VOLUME_DIR"

echo "Copiando JARs para o volume..."
cp "$JAVA_DIR"/target/*.jar "$VOLUME_DIR/"
echo "✓ Volume preparado"
echo ""

#
# 3. Construir containers Docker
#
echo "[3/4] Construindo containers Docker..."
cd "$CORE_DIR"

docker compose down --remove-orphans >/dev/null 2>&1 || true
docker compose build

echo "✓ Docker build concluído"
echo ""

#
# 4. Iniciar CORE GUI com topologia
#
echo "[4/4] Iniciando CORE GUI..."

if [ ! -f "$TOPOLOGY_FILE" ]; then
    echo "❌ Topologia não encontrada:"
    echo "   $TOPOLOGY_FILE"
    exit 1
fi

chmod +x ./core-gui

echo "→ Tentando abrir topologia com 'core-gui -f'..."
if ./core-gui -f "$TOPOLOGY_FILE" 2>/dev/null; then
    exit 0
fi

echo "→ Tentando abrir topologia passando apenas o ficheiro..."
if ./core-gui "$TOPOLOGY_FILE" 2>/dev/null; then
    exit 0
fi

echo "→ Tentando abrir topologia com '--filename'..."
if ./core-gui --filename "$TOPOLOGY_FILE" 2>/dev/null; then
    exit 0
fi

echo "❌ Nenhum dos métodos funcionou."
exit 1
