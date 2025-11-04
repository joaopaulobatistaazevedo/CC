#include "mothership.h"
#include <stdio.h>

#define NAVE_PORT 5000
#define ACK_TIMEOUT 10
#define MAX_RETRIES 5

int main(void)
{
    // Criar contexto da nave-mãe
    MothershipContext *ctx = mothership_create(NAVE_PORT, ACK_TIMEOUT, MAX_RETRIES);
    if (!ctx) {
        printf("Erro: Falha ao criar nave-mãe\n");
        return 1;
    }

    // Registar handlers de mensagens
    mothership_register_handler(ctx, MSG_REQUEST_MISSION, handle_request_mission);
    mothership_register_handler(ctx, MSG_ACK, handle_ack);
    mothership_register_handler(ctx, MSG_MISSION_PROGRESS, handle_progress);
    mothership_register_handler(ctx, MSG_MISSION_COMPLETE, handle_complete);

    // Executar loop principal
    mothership_run(ctx);

    // Cleanup
    mothership_destroy(ctx);

    return 0;
}