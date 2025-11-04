#ifndef MOTHERSHIP_CORE_H
#define MOTHERSHIP_CORE_H

#include "mothership_handlers.h"

#define MAX_HANDLERS 16

// Forward declaration
typedef struct MothershipContext MothershipContext;

// Entry na tabela de handlers
typedef struct MessageHandlerEntry MessageHandlerEntry;

// Funções principais
MothershipContext *mothership_create(uint16_t port, int ack_timeout, int max_retries);

void mothership_destroy(MothershipContext *ctx);

void mothership_register_handler(MothershipContext *ctx, uint8_t msg_type,
                                 MessageHandler handler);

void mothership_run(MothershipContext *ctx);

#endif // MOTHERSHIP_CORE_H