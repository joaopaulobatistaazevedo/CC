# Projeto Rover + Nave-Mãe - TP2 CC

Sistema de comunicação entre rovers marcianos e nave-mãe usando protocolos UDP (com ACK manual) e TCP.

## Compilação e Execução no CORE

### 1. Compilar e Preparar
```bash
cd CC_Fixe
./run-project.sh
```

Este script:
- Compila o projeto Java (`mvn clean package`)
- Copia os JARs para `CORE/volume/`
- Inicia o CORE GUI com a topologia

### 2. Iniciar Simulação no CORE
- Clique no botão **Start** no CORE GUI

### 3. Iniciar Nave-Mãe (nó n10 - NaveMae)
Duplo-clique no nó n10 e execute:
```bash
cd /volume
java -jar meu-projeto-1.0-SNAPSHOT-mothership.jar
```

### 4. Iniciar Rovers (nós n5, n6, n7, n8)
Duplo-clique em cada nó de rover e execute:
```bash
cd /volume
# Rover 1 (n5)
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 10.0.10.1 

# Rover 2 (n6)
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 2 6002 10.0.10.1 

# Rover 3 (n7)
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 3 6003 10.0.10.1

# Rover 4 (n8)
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 4 6004 10.0.10.1 
```

### 5. Abrir Ground Control (nó n9 - GroundControl)
Duplo-clique no nó n9:

**Terminal 1:**
```bash
cd /volume
python3 -m http.server 3000
```

**Terminal 2 (mesmo nó n9):**
```bash
firefox http://localhost:3000/ground-control.html
```

## Nota Importante

O ficheiro `ground-control.js` está configurado para comunicar com a nave-mãe no IP **10.0.10.1:8080** (IP interno do CORE). Se precisar testar fora do CORE, altere a linha:

```javascript
const API_URL = 'http://10.0.10.1:8080/api';
```

para:

```javascript
const API_URL = 'http://localhost:8080/api';
```

## Topologias de Teste

Na pasta `CORE/volume/` existem 3 topologias para testes de condições adversas:
- `topologia_ProjetoCC.xml` - Rede ideal
- `topologia_Delay.xml` - Latência elevada (2-4s)
- `topologia_Dups.xml` - Duplicação de pacotes (25-32%)
- `topologia_Loss.xml` - Perda de pacotes (25-50%)

