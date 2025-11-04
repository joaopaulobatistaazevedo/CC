# Sistema Rover + Nave-Mãe - Versão Refatorada

## Estrutura do Projeto

O código foi reorganizado em módulos separados com responsabilidades bem definidas:

### Rover
```
rover/
├── main.c                 # Ponto de entrada, parsing de argumentos
├── rover_core.c/h         # Lógica principal, gestão de handlers
├── rover_handlers.c       # Implementação dos handlers de mensagens
├── rover_protocol.c/h     # Camada de protocolo (ACKs, retransmissões)
├── rover_transport.c/h    # Abstração da camada de transporte
├── message_format.h       # Formato das mensagens (compartilhado)
└── Makefile              # Build system
```

### Nave-Mãe
```
mothership/
├── mothership_main.c              # Ponto de entrada
├── mothership_core.c/h            # Lógica principal, gestão de handlers
├── mothership_handlers.c          # Implementação dos handlers
├── mothership_protocol.c/h        # Camada de protocolo
├── mothership_transport.c/h       # Abstração da camada de transporte
├── mothership_rover_mgmt.c/h      # Gestão de rovers registados
├── mothership_mission_mgmt.c/h    # Gestão e atribuição de missões
├── message_format.h               # Formato das mensagens (compartilhado)
└── Makefile                       # Build system
```

## Melhorias Implementadas

### 1. Sistema de Callbacks/Handlers (#2)

O sistema agora usa uma **tabela de handlers** para processar mensagens em ambos (rover e nave):

**Rover:**
```c
rover_register_handler(ctx, MSG_ASSIGN_MISSION, handle_assign_mission);
```

**Nave-Mãe:**
```c
mothership_register_handler(ctx, MSG_REQUEST_MISSION, handle_request_mission);
mothership_register_handler(ctx, MSG_MISSION_PROGRESS, handle_progress);
mothership_register_handler(ctx, MSG_MISSION_COMPLETE, handle_complete);
```

**Vantagens:**
- Adicionar novos tipos de mensagens é trivial (basta criar handler e registar)
- Código mais organizado e modular
- Facilita testes unitários
- Elimina switches/if-else gigantes

### 2. Abstração da Camada de Transporte (#6)

Interface genérica `Transport` com operações abstratas:

```c
typedef struct {
    int (*init)(Transport *transport, uint16_t local_port);
    int (*send)(Transport *transport, Message *msg);
    int (*receive)(Transport *transport, Message *msg, ...);
    void (*destroy)(Transport *transport);
} TransportOps;
```

**Vantagens:**
- Trocar UDP por TCP/WebSocket/etc requer apenas nova implementação
- Facilita mocking para testes
- Isolamento de dependências de rede
- Possibilidade de múltiplos transportes simultâneos

**Exemplo de extensão:**
```c
Transport* transport_tcp_create(...);  // Implementação TCP
Transport* transport_websocket_create(...);  // WebSocket
```

### 3. Separação em Módulos (#8)

Cada módulo tem responsabilidade única:

#### **Rover**
- **rover_transport.c/h** - Gestão de sockets e I/O de rede
- **rover_protocol.c/h** - Lógica de retransmissão e ACKs
- **rover_core.c/h** - Coordenação geral e sistema de handlers
- **rover_handlers.c** - Handlers específicos (assign_mission)

#### **Nave-Mãe**
- **mothership_transport.c/h** - Gestão de sockets e I/O de rede
- **mothership_protocol.c/h** - Lógica de retransmissão e ACKs
- **mothership_rover_mgmt.c/h** - Gestão e registo de rovers
- **mothership_mission_mgmt.c/h** - Gestão e atribuição de missões
- **mothership_core.c/h** - Coordenação geral e sistema de handlers
- **mothership_handlers.c** - Handlers específicos (request, progress, complete)

## Compilação

### Rover
```bash
cd rover/
make clean
make
```

### Nave-Mãe
```bash
cd mothership/
make clean
make
```

## Uso

### Iniciar a Nave-Mãe
```bash
./mothership
```

### Iniciar Rovers
Exatamente igual à versão original:

```bash
./rover <ROVER_ID> <PORTA> <CAP1> [CAP2] ...
```

Exemplo:
```bash
./rover 1 6001 CAMERA DRILL
./rover 2 6002 CAMERA
./rover 3 6003 DRILL ANALYSIS
```

## Extensibilidade

### Adicionar novo handler (Rover)

```c
// Em rover_handlers.c
void handle_telemetry_request(RoverContext *ctx, Message *msg) {
    // Processar pedido de telemetria
}

// Em main.c
rover_register_handler(ctx, MSG_TELEMETRY, handle_telemetry_request);
```

### Adicionar novo handler (Nave-Mãe)

```c
// Em mothership_handlers.c
void handle_telemetry(MothershipContext *ctx, Message *msg, 
                     struct sockaddr_in *sender) {
    // Processar telemetria recebida
}

// Em mothership_main.c
mothership_register_handler(ctx, MSG_TELEMETRY, handle_telemetry);
```

### Adicionar novo transporte

```c
// Criar rover_transport_tcp.c
Transport* transport_tcp_create(const char *ip, uint16_t port) {
    // Implementar TransportOps para TCP
}

// Em main.c
Transport *tcp_transport = transport_tcp_create("127.0.0.1", 5000);
```

### Adicionar configuração externa

```c
// Modificar rover_create para aceitar struct de configuração
typedef struct {
    char mothership_ip[64];
    uint16_t mothership_port;
    int ack_timeout;
    int max_retries;
} RoverConfig;
```


## Arquitetura Modular

### Camadas da Arquitetura

```
┌─────────────────────────────────────────┐
│         Application Layer               │
│  (main.c, handlers.c)                   │
├─────────────────────────────────────────┤
│         Core Layer                      │
│  (rover_core / mothership_core)         │
│  - Handler registration & dispatch      │
│  - Main event loop                      │
├─────────────────────────────────────────┤
│         Business Logic Layer            │
│  Rover: mission execution               │
│  Nave: rover_mgmt + mission_mgmt        │
├─────────────────────────────────────────┤
│         Protocol Layer                  │
│  (protocol.c/h)                         │
│  - Reliable delivery (ACKs, retries)    │
│  - Message serialization                │
├─────────────────────────────────────────┤
│         Transport Layer                 │
│  (transport.c/h)                        │
│  - Network I/O abstraction              │
│  - Socket management                    │
└─────────────────────────────────────────┘
```

### Vantagens da Modularização

✅ **Separação de Responsabilidades**: Cada módulo tem uma função clara  
✅ **Baixo Acoplamento**: Módulos comunicam através de interfaces bem definidas  
✅ **Alta Coesão**: Funcionalidades relacionadas agrupadas  
✅ **Testabilidade**: Cada módulo pode ser testado isoladamente  
✅ **Reusabilidade**: Camadas inferiores podem ser reutilizadas noutros projetos  
✅ **Manutenibilidade**: Mudanças localizadas, não propagam erros  
✅ **Extensibilidade**: Fácil adicionar novos handlers, transportes, etc