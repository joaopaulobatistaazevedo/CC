#!/bin/bash
#
# Script completo para compilar, configurar e iniciar o projeto CORE
# com abertura automática da topologia
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
CORE_DIR="$SCRIPT_DIR/CORE"

echo "=========================================="
echo "  Iniciando setup completo do projeto"
echo "=========================================="
echo ""

# 1. Compilar projeto Java
echo "[1/4] Compilando projeto Maven..."
if [ -d "$SCRIPT_DIR/cc_java" ]; then
  cd "$SCRIPT_DIR/cc_java"
  mvn clean package
  echo "✓ Compilação concluída"
else
  echo "⚠ Diretório cc_java não encontrado. A ignorar compilação..."
fi
echo ""

# 2. Executar setup
echo "[2/4] Executando setup.sh..."
cd "$SCRIPT_DIR"
if [ -f "./setup.sh" ]; then
  chmod +x ./setup.sh
  ./setup.sh
  echo "✓ Setup concluído"
else
  echo "⚠ setup.sh não encontrado"
fi
echo ""

# 3. Navegar para diretório CORE
echo "[3/4] Navegando para diretório CORE..."
if [ -d "$CORE_DIR" ]; then
  cd "$CORE_DIR"
  echo "✓ Diretório CORE: $CORE_DIR"
else
  echo "✗ Erro: Diretório CORE não encontrado em $CORE_DIR"
  exit 1
fi
echo ""

# 4. Iniciar CORE GUI com topologia usando start.sh
echo "[4/4] Iniciando CORE GUI com topologia..."
if [ -f "./start.sh" ]; then
  chmod +x ./start.sh
  
  echo ""
  echo "=========================================="
  echo "  🚀 Abrindo CORE GUI com topologia"
  echo "=========================================="
  echo ""
  
  ./start.sh
  
else
  echo "✗ Erro: start.sh não encontrado em $CORE_DIR"
  exit 1
fi