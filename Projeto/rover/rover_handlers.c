#include "rover_handlers.h"
#include <stdio.h>
#include <unistd.h>

static void execute_mission(RoverHandlerContext *hctx, Message *msg)
{
    printf("[Rover %d] A executar missão %u (duração: %us, update: %us)...\n",
           hctx->rover_id, msg->mission_id, msg->payload.assign.duration_seconds,
           msg->payload.assign.update_interval_seconds);

    int total_updates = msg->payload.assign.duration_seconds / msg->payload.assign.update_interval_seconds;
    if (total_updates == 0)
        total_updates = 1;

    for (int i = 0; i <= total_updates; i++)
    {
        uint8_t percent = (i * 100) / total_updates;

        if (!protocol_send_progress(hctx->protocol, msg->mission_id, percent))
        {
            printf("[Rover %d] ERRO: Falha ao enviar progresso da missão %u\n",
                   hctx->rover_id, msg->mission_id);
            return;
        }

        if (i < total_updates)
            sleep(msg->payload.assign.duration_seconds);
    }

    if (!protocol_send_complete(hctx->protocol, msg->mission_id))
    {
        printf("[Rover %d] ERRO: Falha ao enviar conclusão da missão %u\n",
               hctx->rover_id, msg->mission_id);
        return;
    }

    printf("[Rover %d] Missão %u concluída com sucesso!\n",
           hctx->rover_id, msg->mission_id);
}

void handle_assign_mission(RoverHandlerContext *hctx, Message *msg)
{
    printf("[Rover %d] Missão %u atribuída!\n",
           hctx->rover_id, msg->mission_id);

    protocol_send_ack(hctx->protocol, msg->mission_id);

    execute_mission(hctx, &msg);

    printf("[Rover %d] A aguardar nova missão...\n", hctx->rover_id);
    if (!protocol_send_request_mission(hctx->protocol,
                                       hctx->capabilities,
                                       hctx->capability_count))
    {
        printf("[Rover %d] AVISO: Falha ao pedir nova missão\n", hctx->rover_id);
    }
}
