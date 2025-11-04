#include "mothership_handlers.h"
#include <stdio.h>

void handle_request_mission(MothershipHandlerContext *hctx, Message *msg, struct sockaddr_in *sender)
{
    uint8_t rover_id = msg->data.request.rover_id;
    uint8_t cap_count = msg->data.request.capability_count;

    RoverInfo *r = rover_manager_find_rover(hctx->rover_mgr, rover_id);
    if (!r) {
        rover_manager_register_rover(hctx->rover_mgr, rover_id, 
                                     msg->data.request.capabilities, 
                                     cap_count, *sender);
        r = rover_manager_find_rover(hctx->rover_mgr, rover_id);
    } else {
        r->addr = *sender;
        r->waiting = 1;
        printf("[Nave-Mãe] Rover %u solicitou nova missão\n", rover_id);
    }

    if (r) {
        mission_manager_assign_mission_to_rover(hctx->mission_mgr, hctx->protocol, r);
    }
}


void handle_ack(MothershipHandlerContext *hctx, Message *msg, 
               struct sockaddr_in *sender)
{
    (void)hctx;
    (void)sender;
    
    // ACKs são tratados internamente pelo reliable_send
    printf("[Nave-Mãe] ACK recebido do Rover %u (ref_type %d, ref_id %u)\n",
           msg->data.ack.rover_id, msg->data.ack.ref_type,
           msg->data.ack.ref_id);
}

void handle_progress(MothershipHandlerContext *hctx, Message *msg, 
                    struct sockaddr_in *sender)
{
    (void)hctx;
    (void)sender;
    
    printf("[Nave-Mãe] Rover %u progresso missão %u: %u%%\n",
           msg->data.progress.rover_id, msg->data.progress.mission_id,
           msg->data.progress.progress_percent);
}

void handle_complete(MothershipHandlerContext *hctx, Message *msg, 
                    struct sockaddr_in *sender)
{
    (void)sender;
    
    printf("[Nave-Mãe] Rover %u completou missão %u: %s\n",
           msg->data.complete.rover_id, msg->data.complete.mission_id,
           msg->data.complete.summary);

    RoverInfo *r = rover_manager_find_rover(hctx->rover_mgr, 
                                           msg->data.complete.rover_id);
    if (r) {
        r->waiting = 1;
    }
}