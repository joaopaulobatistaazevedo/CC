#include "mothership_handlers.h"
#include <stdlib.h>
#include <stdio.h>

struct mothershipHandlerContext
{
    RoverManager *rover_mgr;
    MissionManager *mission_mgr;
    ProtocolContext *protocol;
};

// Construtor do HandlerContext
MothershipHandlerContext *mothership_handler_context_create(ProtocolContext *protocol,
                                                            RoverManager *rover_mgr,
                                                            MissionManager *mission_mgr)
{
    MothershipHandlerContext *ctx = malloc(sizeof(MothershipHandlerContext));
    if (!ctx)
        return NULL;

    ctx->protocol = protocol;
    ctx->rover_mgr = rover_mgr;
    ctx->mission_mgr = mission_mgr;

    return ctx;
}

void handle_request_mission(MothershipHandlerContext *hctx, Message *msg, struct sockaddr_in *sender)
{
    uint8_t rover_id = msg->payload.request.rover_id;
    uint8_t cap_count = msg->payload.request.capability_count;

    RoverInfo *r = rover_manager_find_rover(hctx->rover_mgr, rover_id);
    if (!r)
    {
        rover_manager_register_rover(hctx->rover_mgr, rover_id,
                                     msg->payload.request.capabilities,
                                     cap_count, *sender);
        r = rover_manager_find_rover(hctx->rover_mgr, rover_id);
    }
    else
    {
        rover_manager_set_address(hctx->rover_mgr, rover_id, *sender);
        rover_manager_set_waiting(hctx->rover_mgr, rover_id, 1);
        printf("[Nave-Mãe] Rover %u solicitou nova missão\n", rover_id);
    }

    if (r)
    {
        mission_manager_assign_mission_to_rover(hctx->mission_mgr, hctx->protocol, r);
    }
}

void handle_progress(MothershipHandlerContext *hctx, Message *msg,
                     struct sockaddr_in *sender)
{
    (void)hctx;
    (void)sender;

    printf("[Nave-Mãe] Rover %u progresso missão %u: %u%%\n",
           msg->payload.progress.rover_id, msg->mission_id,
           msg->payload.progress.progress_percent);
}

void handle_complete(MothershipHandlerContext *hctx, Message *msg,
                     struct sockaddr_in *sender)
{
    (void)sender;

    printf("[Nave-Mãe] Rover %u completou missão %u: %s\n",
           msg->payload.complete.rover_id, msg->mission_id,
           msg->payload.complete.summary);

        RoverInfo *r = rover_manager_find_rover(hctx->rover_mgr,
                                            msg->payload.complete.rover_id);
    if (r)
    {
        rover_manager_set_waiting(hctx->rover_mgr, msg->payload.complete.rover_id, 1);
    }
}