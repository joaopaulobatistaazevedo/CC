# Projeto Rover + Nave-Mãe (Java)

## Compilação

```bash
./build.sh
```

## Execução

Terminal 1 (Nave-Mãe):

```bash
./run_mothership.sh
# ou
java -jar mothership.jar
```

Terminal 2+ (Rovers):

```bash
./run_rover.sh 1 6001 CAMERA DRILL
./run_rover.sh 2 6002 CAMERA
./run_rover.sh 3 6003 DRILL ANALYSIS
```

## Estrutura

```
src/
├── common/         Protocolo
├── transport/      Camada de transporte
├── protocol/       Lógica de ACKs
├── rover/          Implementação rover
└── mothership/     Implementação nave
```

Para documentação completa, veja README-Java.md

# Limpar tudo (equivalente a make clean)

mvn clean

# Compilar e gerar os 2 JARs

mvn package

OU
mvn clean package

Executar os dois JARs
java -jar target/meu-projeto-1.0-SNAPSHOT-mothership.jar
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar

EXEMPLO:
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 CAMERA DRILL
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 2 6002 CAMERA ANALYSIS
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 3 6003 CAMERA WEATHER
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 4 6004 CAMERA DRILL ANALYSIS

Alternativa: correr diretamente com Maven (exec:java)

# Mothership

mvn clean compile exec:java -Dexec.mainClass="mothership.MothershipMain"

# Rover

mvn clean compile exec:java -Dexec.mainClass="rover.RoverMain"

FECHAR AS PORTAS
pkill -f "mothership.jar"
pkill -f "rover.jar"
