#include "rover_handlers.h"
#include <stdio.h>
#include <unistd.h>

static void execute_mission(RoverHandlerContext *hctx, AssignMissionMsg *assign)
{
    printf("[Rover %d] A executar missão %u (duração: %us, update: %us)...\n",
           hctx->rover_id, assign->mission_id, assign->duration_seconds,
           assign->update_interval_seconds);

    int total_updates = assign->duration_seconds / assign->update_interval_seconds;
    if (total_updates == 0)
        total_updates = 1;

    for (int i = 0; i <= total_updates; i++)
    {
        uint8_t percent = (i * 100) / total_updates;

        if (!protocol_send_progress(hctx->protocol, assign->mission_id, percent))
        {
            printf("[Rover %d] ERRO: Falha ao enviar progresso da missão %u\n",
                   hctx->rover_id, assign->mission_id);
            return;
        }

        if (i < total_updates)
            sleep(assign->update_interval_seconds);
    }

    if (!protocol_send_complete(hctx->protocol, assign->mission_id))
    {
        printf("[Rover %d] ERRO: Falha ao enviar conclusão da missão %u\n",
               hctx->rover_id, assign->mission_id);
        return;
    }

    printf("[Rover %d] Missão %u concluída com sucesso!\n",
           hctx->rover_id, assign->mission_id);
}

void handle_assign_mission(RoverHandlerContext *hctx, Message *msg)
{
    printf("[Rover %d] Missão %u atribuída!\n",
           hctx->rover_id, msg->data.assign.mission_id);

    protocol_send_ack(hctx->protocol, msg->data.assign.mission_id);

    execute_mission(hctx, &msg->data.assign);

    printf("[Rover %d] A aguardar nova missão...\n", hctx->rover_id);
    if (!protocol_send_request_mission(hctx->protocol,
                                       hctx->capabilities,
                                       hctx->capability_count))
    {
        printf("[Rover %d] AVISO: Falha ao pedir nova missão\n", hctx->rover_id);
    }
}
