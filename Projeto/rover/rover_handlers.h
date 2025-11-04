#ifndef ROVER_HANDLERS_H
#define ROVER_HANDLERS_H

#include "rover_protocol.h"
#include "message_format.h"

// Estrutura mínima passada aos handlers
typedef struct RoverHandlerContext
{
    ProtocolContext *protocol;
    uint8_t rover_id;
    uint8_t *capabilities;
    uint8_t capability_count;
} RoverHandlerContext;

// Message handler callback type
typedef void (*MessageHandler)(RoverHandlerContext *ctx, Message *msg);

// Prototypes dos handlers
void handle_assign_mission(RoverHandlerContext *hctx, Message *msg);
void handle_ack(RoverHandlerContext *hctx, Message *msg);

#endif
