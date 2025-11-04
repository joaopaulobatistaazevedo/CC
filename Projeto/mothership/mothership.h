#ifndef MOTHERSHIP_CORE_H
#define MOTHERSHIP_CORE_H

#include "mothership_handlers.h"

#define MAX_HANDLERS 16

// Forward declaration
typedef struct MothershipContext MothershipContext;

// Entry na tabela de handlers
typedef struct
{
    uint8_t msg_type;
    MessageHandler handler;
} MessageHandlerEntry;

// Contexto principal da nave-mãe
struct MothershipContext
{
    uint16_t port;

    ProtocolContext *protocol;
    RoverManager *rover_mgr; // posteriormente atualizar devido a telemetria
    MissionManager *mission_mgr;

    // Tabela de handlers
    MessageHandlerEntry handlers[MAX_HANDLERS];
    int handler_count;

    // Estado
    int running;
};

// Funções principais
MothershipContext *mothership_create(uint16_t port, int ack_timeout, int max_retries);

void mothership_destroy(MothershipContext *ctx);

void mothership_register_handler(MothershipContext *ctx, uint8_t msg_type,
                                 MessageHandler handler);

void mothership_run(MothershipContext *ctx);

#endif // MOTHERSHIP_CORE_H