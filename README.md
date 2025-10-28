# CC_Fixe – Protocolo de Missões e Telemetria

## Sumário

- [Mission Link](#mission-link)
- [Mission Request / Assign / ACK](#mission-request-assign-ack)
- [Progress Report](#progress-report)
- [Mission Completion](#mission-completion)
- [Telemetria](#telemetria)
- [Arquitetura do Projeto](#arquitetura-do-projeto)

---

## Mission Link

Fluxo de comunicação entre Rover e Nave-Mãe via UDP (MissionLink):

```
Rover -> NaveMae : REQUEST_MISSION(seq=1201)
NaveMae -> Rover : ASSIGN_MISSION(seq=1201, mission_id=M-001)
Rover -> NaveMae : ACK(seq=1201)       # confirmação de receção da missão
... Rover executa missão ...
Rover -> NaveMae : MISSION_PROGRESS(seq=1202, progress=25)
NaveMae -> Rover : ACK(seq=1202)
...
Rover -> NaveMae : MISSION_COMPLETE(seq=1230)
NaveMae -> Rover : ACK(seq=1230)
```

---

## Mission Request / Assign / ACK (UDP)

### REQUEST_MISSION

```json
{
  "type": "REQUEST_MISSION",
  "seq": 1201,
  "rover_id": "R-002",
  "status": "READY",
  "capabilities": ["camera", "drill"]
}
```

**Notas:**

- Definir timeout e reenviar até receber `ASSIGN_MISSION`.
- O rover_id pode ser incluído mesmo que a Nave-Mãe já conheça o rover.

### ASSIGN_MISSION

```json
{
  "type": "ASSIGN_MISSION",
  "task": "CAPTURE_IMAGES",
  "seq": 1201,
  "mission_id": "M-001",
  "area": {
    "x1": 100,
    "y1": 50,
    "x2": 120,
    "y2": 70
  },
  "parameters": {
    "image_count": 10,
    "resolution": [1920, 1080]
  },
  "duration_seconds": 1800,
  "update_interval_seconds": 120
}
```

```json
{
  "type": "ASSIGN_MISSION",
  "task": "MAP_ZONE",
  "seq": 1202,
  "mission_id": "M-002",
  "area": {
    "x1": 200,
    "y1": 100,
    "x2": 250,
    "y2": 150
  },
  "duration_seconds": 2400,
  "update_interval_seconds": 120
}
```

```json
{
  "type": "ASSIGN_MISSION",
  "task": "COLLECT_SAMPLE",
  "seq": 1203,
  "mission_id": "M-003",
  "target_location": {
    "x": 85.3,
    "y": 40.7
  },
  "parameters": {
    "sample_type": "soil",
    "depth_cm": 10
  },
  "duration_seconds": 900,
  "update_interval_seconds": 60
}
```

**Notas:**

- Implementar prioridade posteriormente com campo `"priority": "HIGH"`.
- Meter a area a ser um retangulo ou um circulo etc.

### ACK

```json
{
  "type": "ACK",
  "seq": 1201,
  "ref_type": "ASSIGN_MISSION",
  "ref_id": "M-001",
  "rover_id": "R-002"
}
```

- Timeout deve ser relativamente longo.
- Passar `mission_id` e parâmetros da missão.

---

## Progress Report

### MISSION_PROGRESS

```json
{
  "type": "MISSION_PROGRESS",
  "seq": 1202,
  "mission_id": "M-001",
  "rover_id": "R-002",
  "timestamp": "2025-10-21T12:15:00Z",
  "progress_percent": 45.0,
  "status": "navigating"
}
```

### ACK

```json
{
  "type": "ACK",
  "seq": 1202,
  "ref_type": "MISSION_PROGRESS",
  "ref_id": "M-001",
  "rover_id": "R-002"
}
```

**Notas:**

- Enviar periodicamente ou ao completar tarefas específicas.

---

## Mission Completion

### MISSION_COMPLETE

```json
{
  "type": "MISSION_COMPLETE",
  "seq": 1230,
  "mission_id": "M-001",
  "rover_id": "R-002",
  "result": "SUCCESS",
  "summary": "10 images collected"
}
```

### ACK

```json
{
  "type": "ACK",
  "seq": 1230,
  "ref_type": "MISSION_COMPLETE",
  "ref_id": "M-001",
  "rover_id": "R-002"
}
```

---

## Telemetria (TCP)

- Comunicação via TCP
- Taxa de atualização configurável
- Campos essenciais:

```json
{
  "type": "TELEMETRY",
  "rover_id": "R-002",
  "mission_id": "M-001",
  "timestamp": "2025-10-21T12:00:00Z",
  "position": [10.5, 15.2, 0.0],
  "temperatura": 22.5,
  "radiation": 0.03,
  "humidade": 40.2,
  "vento": 3.5,
  "status": "em_missao",
  "battery": 74.2,
  "speed": 1.3,
  "emMovimento": true
}
```

**Notas:**

- Estado do rover: `"disponivel"`, `"em_missao"`, `"recharging"`.
- Bateria mínima deve ser considerada para aceitar missões.
- Recharging automático se bateria insuficiente.
- paineis solares
- deverá ter um pequeno consumo contínuo (associado a manter os sistemas de telemetria)
- a certas horas do dia (e a recarga ate pode variar com a luminosidade) recarrega naturalmente
- atribuir uma carga mínima necessária para aceitar determinadas missões - carga mínima deve poder acomodar uma "noite" a enviar telemetria
- comunicar estado Recharging na telemetria se não tiver bateria para qualquer missão

**Missoes (atualizar estado da missao atraves de UDP)**

- Mapear zona
- Recolher Amostra
- Tirar foto, vídeo

## Arquitetura do Projeto

```
project/
│
├── rover/                     # Código que roda nos rovers
│   ├── mission_client.py      # Cliente UDP MissionLink
│   ├── telemetry_client.py    # Cliente TCP TelemetryStream
│   └── config.json            # ID, posição inicial, parâmetros do rover
│
├── nave_mae/                  # Servidor central
│   ├── mission_server.py      # UDP MissionLink
│   ├── telemetry_server.py    # TCP TelemetryStream
│   ├── observation_api.py     # API HTTP/WebSocket para Ground Control
│   └── utils.py               # Funções auxiliares (logs, validação, parsing)
│
├── ground_control/            # Interface humana
│   ├── client_api.py          # Consome API da Nave-Mãe
│   └── static/                # HTML/CSS/JS painel
│
├── common/                    # Código partilhado
│   ├── message_format.py      # Serialização e validação JSON
│   └── utils.py               # Funções auxiliares comuns
│
└── tests/
    ├── rover/
    ├── nave_mae/
    └── ground_control/
```

**Considerações adicionais:**

- Implementar TCP parcial na camada de aplicação para integridade de pacotes UDP.
- Inicialização automática do CORE, telemetria e missões.
- Ground Control interage via API HTTP para obter estatísticas e controlar missões.
