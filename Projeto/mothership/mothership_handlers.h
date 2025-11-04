#ifndef HANDLERS_H
#define HANDLERS_H

#include "mothership_mission_mgmt.h"
#include <netinet/in.h>
#include <stdint.h>

// mini-contexto que os handlers vão receber
typedef struct
{
    RoverManager *rover_mgr;
    MissionManager *mission_mgr;
    ProtocolContext *protocol;
} MothershipHandlerContext;

// assinatura dos handlers
typedef void (*MessageHandler)(MothershipHandlerContext *ctx, Message *msg, struct sockaddr_in *sender);

// declarações dos handlers concretos
void handle_request_mission(MothershipHandlerContext *ctx, Message *msg, struct sockaddr_in *sender);
void handle_ack(MothershipHandlerContext *ctx, Message *msg, struct sockaddr_in *sender);
void handle_progress(MothershipHandlerContext *ctx, Message *msg, struct sockaddr_in *sender);
void handle_complete(MothershipHandlerContext *ctx, Message *msg, struct sockaddr_in *sender);

#endif // HANDLERS_H
