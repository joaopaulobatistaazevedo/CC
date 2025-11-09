# Projeto Rover + Nave-Mãe (Java)

## Compilação

```bash
mvn package
#ou
mvn clean package
```

## Execução

Terminal 1 (Nave-Mãe):

```bash
java -jar target/meu-projeto-1.0-SNAPSHOT-mothership.jar
```

Terminal 2+ (Rovers):

```bash
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 1 6001 CAMERA DRILL
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 2 6002 CAMERA ANALYSIS
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 3 6003 CAMERA WEATHER
java -jar target/meu-projeto-1.0-SNAPSHOT-rover.jar 4 6004 CAMERA DRILL ANALYSIS
```

## Limpar

```bash
mvn clean
```
## Ground Control

Para abrir o **Ground Control**, executar na pasta raiz do projeto:

```bash
python3 -m http.server 3000
```
E depois, abrir no browser:
http://localhost:3000/ground-control.html

## Estrutura

```
src/
 ├──main/
     ├──java/
          ├── common/         Protocolo
          ├── transport/      Camada de transporte
          ├── protocol/       Lógica de ACKs
          ├── rover/          Implementação rover
          └── mothership/     Implementação nave
```

FECHAR AS PORTAS
pkill -f "mothership.jar"
pkill -f "rover.jar"
