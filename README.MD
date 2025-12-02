# Projeto Rover + Nave-Mãe (Java)

## 📦 Compilação

```bash
mvn clean package
# ou
mvn package
```

## 🚀 Execução

### Terminal 1: Nave-Mãe

```bash
java -jar meu-projeto-1.0-SNAPSHOT-mothership.jar
```

### Terminal 2+: Rovers

```bash
<<<<<<< HEAD
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 10.0.10.1  CAMERA DRILL
java -jar CORE/volume//meu-projeto-1.0-SNAPSHOT-rover.jar 2 6002 127.0.0.1
 CAMERA ANALYSIS
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 3 6003 CAMERA WEATHER
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 4 6004 CAMERA DRILL ANALYSIS
=======
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 10.0.10.1  CAMERA DRILL
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 2 6002 CAMERA ANALYSIS
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 3 6003 CAMERA WEATHER
java -jar meu-projeto-1.0-SNAPSHOT-rover.jar 4 6004 CAMERA DRILL ANALYSIS
>>>>>>> 2962e9024712f48101246956e1b130d3f3dcec56
```

## 🧹 Limpeza

```bash
mvn clean
```

## 🌐 Ground Control

Para abrir o **Ground Control**:

```bash
python3 -m http.server 3000
```

Depois, abrir no browser: [http://localhost:3000/ground-control.html](http://localhost:3000/ground-control.html)

## 📁 Estrutura do Projeto

```
src/
 ├── main/
     ├── java/
          ├── common/         # Protocolo
          ├── transport/      # Camada de transporte
          ├── protocol/       # Lógica de ACKs
          ├── rover/          # Implementação do Rover
          └── mothership/     # Implementação da Nave-Mãe
```

<!-- ### Exemplo de inicialização de Rover

```java
RoverContext ctx = new RoverContext(
    roverId,
    roverPort,
    caps,
    caps.size(),
    "127.0.0.1",  // IP da nave-mãe
    5000,         // Porta UDP
    9000          // Porta TCP para telemetria
);
``` -->

## 📊 Arquitetura Final

```
┌─────────────┐
│   Rover 1   │
│             │
│  UDP :6001  │──────UDP (missões)─────┐
│  TCP client │──────TCP (telemetria)──┤
└─────────────┘                        │
                                       ▼
                              ┌──────────────────┐
                              │   Nave-Mãe       │
                              │                  │
                              │  UDP :5000       │◄─── Missões/ACKs
                              │  TCP :9000       │◄─── Telemetria
                              │  HTTP :8080      │◄─── API REST
                              └──────────────────┘
```

```bash
cd CC_Fixe
chmod +x ./run-project.sh
./run-project.sh

