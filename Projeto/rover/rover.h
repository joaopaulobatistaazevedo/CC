#ifndef ROVER_CORE_H
#define ROVER_CORE_H

#include "message_format.h"
#include "rover_transport.h"
#include "rover_protocol.h"
#include "rover_handlers.h"
#include <stdint.h>

#define MAX_CAPS 5
#define MAX_HANDLERS 16

// Forward declaration
typedef struct RoverContext RoverContext;



// Entry na tabela de handlers
typedef struct {
    uint8_t msg_type;
    MessageHandler handler;
} MessageHandlerEntry;

// Contexto principal do Rover
struct RoverContext {
    uint8_t rover_id;
    uint16_t rover_port;
    
    uint8_t capabilities[MAX_CAPS];
    int capability_count;
    
    Transport *transport;
    ProtocolContext *protocol;
    struct sockaddr_in remote_addr;
    
    // Tabela de handlers
    MessageHandlerEntry handlers[MAX_HANDLERS];
    int handler_count;
    
    // Estado
    int running;
};

// Funções principais
RoverContext* rover_create(uint8_t rover_id, uint16_t rover_port,
                          uint8_t *caps, int cap_count,
                          const char *mothership_ip, uint16_t mothership_port);

void rover_destroy(RoverContext *ctx);

void rover_register_handler(RoverContext *ctx, uint8_t msg_type, MessageHandler handler);

void rover_run(RoverContext *ctx);


// Utilitários
uint8_t parse_capability(const char *cap_name);

#endif // ROVER_CORE_H