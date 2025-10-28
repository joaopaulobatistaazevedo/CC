# CC_Fixe

TODO:
-
-
-

Formatar em JSON os dados, com blocos dedicados a cada informação a transmitir (entre eles id de mensagem)

Mission Link

Rover -> NaveMae : REQUEST_MISSION(seq=1201)
NaveMae -> Rover : ASSIGN_MISSION(seq=1201, mission_id=M-001)
Rover -> NaveMae : ACK(seq=1201)       # confirmação de receção da missão
... Rover executa missão ...
Rover -> NaveMae : MISSION_PROGRESS(seq=1202, progress=25)
NaveMae -> Rover : ACK(seq=1202)
...
Rover -> NaveMae : MISSION_COMPLETE(seq=1230)
NaveMae -> Rover : ACK(seq=1230)



Mission Request
- definir timeout
- reenviar até receber Assign Mission
- (vale a pena colocar qual o rover a pedir na mensagem? nao é suposto a nave mae ja conhecer o IP de que recebe?)

  {
  "type": "REQUEST_MISSION",
  "seq": 1201,
  "rover_id": "R-002",
  "status": "READY",
  "capabilities": ["camera","drill"]

}

Assign Mission
- podemos implementar perioridade posteriormente ("priority": "HIGH")

{
  "type": "ASSIGN_MISSION",
  "seq": 1201,
  "mission_id": "M-001",
  "area": {"type":"rect","x1":100,"y1":50,"x2":120,"y2":70},
  "task": "CAPTURE_IMAGES",
  "duration_seconds": 1800,
  "update_interval_seconds": 120,
}


Mission ACK
- definir timeout (relativamente longo)
- passar mission_id e parâmetros


{
  "type": "ACK",
  "seq": 1201,
  "ref_type": "ASSIGN_MISSION",
  "ref_id": "M-001",
  "rover_id": "R-002"
}


  


Progress Report
- mission% (estimado)
- tarefa atual
- enviar periodicamente e/ou aquando de tarefas executadas

  {
  "type": "MISSION_PROGRESS",
  "seq": 1202,
  "mission_id": "M-001",
  "rover_id": "R-002",
  "timestamp": "2025-10-21T12:15:00Z",
  "progress_percent": 45.0,
  "status": "navigating",
}



{
  "type": "ACK",
  "seq": 1202,
  "ref_type": "MISSION_PROGRESS",
  "ref_id": "M-001",
  "rover_id": "R-002"
}

Mission FYN
- enviar resultados da missão
- deve esperar ACK (timeout)

  {
  "type": "MISSION_COMPLETE",
  "seq": 1230,
  "mission_id": "M-001",
  "rover_id": "R-002",
  "result": "SUCCESS",
  "summary": "10 images collected"

}

{
  "type": "ACK",
  "seq": 1230,
  "ref_type": "MISSION_COMPLETE",
  "ref_id": "M-001",
  "rover_id": "R-002"
}




——————————————————————————————————
Nave-Mãe UDP ordens para rovers (cada um com um router)

Protocolo de aplicação para garantir que pacotes chegam com integridade
(Implementar TCP parcial nesta merda em camada de aplicação)


Rovers devolvem telemetria em TCP

MotherShip com configuração predefinida dos rovers que tem (e IPS) e rovers igual para a mae
OU
Incializar com pedidos de inscrição dos rovers para a nave mae

Nave mae pode nem conhecer os rovers e so mandar para qualquer disponivel desempenhar (meh)
——————————————————————————————————
——————————————————————————————————
Ground Control -> Planeta base que gere a nave-mae
API HTTP para comunicação
http:// … que apenas devolve a info pedida (como um comando)

Obter estatisticas e display das mesmas (display é extra, faz simples)

————————
- Automatizar inicialização do CORE :
————————

Telemetria e missoes e requerimentos das mesmas por definir

Telemetria (definir rate de update)
- Coordenadas (x,y,z)
- Orientação º
- Temperatura
- Vento
- Inclinação º
- Humidade
- Radiação
- Pressão atmosférica
- Velocidade
- emMovimento: T/F
- Luminosidade(?)
- Energia / Combustível % (recarregar com luminosidade)
- Estado (Idle / Missao em desempenho / Resting)
    - PROGRESSO DA MISSAO (depende de cada uma os parametros especificos)
 
  {
  "type":"TELEMETRY",
  "rover_id":"R-002",
  "mission_id": "M-001",        # null if idle
  "timestamp":"2025-10-21T12:00:00Z",
  "position":[10.5,15.2,0.0],
  "temperatura":
  "radiation": 0.03
  "Humidade":
  "vento":
  "status":"em_missao", (disponivel, recharging)
  "battery":74.2, (deve ter um minimo para aceitar uma missão)
  "speed":1.3,
}
\n



Missoes (atualizar estado da missao atraves de UDP)
- Mapear zona
- Recolher Amostra
- Tirar foto, vídeo
- 

ENERGIA
- paineis solares
- deverá ter um pequeno consumo contínuo (associado a manter os sistemas de telemetria)
- a certas horas do dia (e a recarga ate pode variar com a luminosidade) recarrega naturalmente
- atribuir uma carga mínima necessária para aceitar determinadas missões
- carga mínima deve poder acomodar uma "noite" a enviar telemetria
- comunicar estado Recharging na telemetria se não tiver bateria para qualquer missão


