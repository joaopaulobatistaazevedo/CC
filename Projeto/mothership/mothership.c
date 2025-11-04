#include "mothership.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

struct MessageHandlerEntry
{
    uint8_t msg_type;
    MessageHandler handler;
};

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

MothershipContext *mothership_create(uint16_t port, int ack_timeout, int max_retries)
{
    MothershipContext *ctx = (MothershipContext *)malloc(sizeof(MothershipContext));
    if (!ctx)
        return NULL;

    ctx->port = port;
    ctx->handler_count = 0;
    ctx->running = 1;

    // Criar transporte
    ctx->protocol = protocol_create_udp(port, ack_timeout, max_retries);
    if (!ctx->protocol)
    {
        free(ctx);
        return NULL;
    }

    // Criar gestores
    ctx->rover_mgr = rover_manager_create();
    if (!ctx->rover_mgr)
    {
        protocol_destroy(ctx->protocol);
        free(ctx);
        return NULL;
    }

    ctx->mission_mgr = mission_manager_create();
    if (!ctx->mission_mgr)
    {
        rover_manager_destroy(ctx->rover_mgr);
        protocol_destroy(ctx->protocol);
        free(ctx);
        return NULL;
    }

    mission_manager_init_default_missions(ctx->mission_mgr);

    return ctx;
}

void mothership_destroy(MothershipContext *ctx)
{
    if (!ctx)
        return;

    mission_manager_destroy(ctx->mission_mgr);
    rover_manager_destroy(ctx->rover_mgr);
    protocol_destroy(ctx->protocol);

    free(ctx);
}

void mothership_register_handler(MothershipContext *ctx, uint8_t msg_type,
                                 MessageHandler handler)
{
    if (ctx->handler_count >= MAX_HANDLERS)
    {
        printf("[Nave-Mãe] ERRO: Limite de handlers atingido\n");
        return;
    }

    ctx->handlers[ctx->handler_count].msg_type = msg_type;
    ctx->handlers[ctx->handler_count].handler = handler;
    ctx->handler_count++;
}

void mothership_run(MothershipContext *ctx)
{
    printf("[Nave-Mãe] Servidor iniciado na porta %d\n", ctx->port);

    while (ctx->running)
    {
        Message recv_msg;
        struct sockaddr_in rover_addr;

        int received = protocol_receive(ctx->protocol, &recv_msg, &rover_addr, -1);

        if (!received)
        {
            continue;
        }

        // SEMPRE enviar ACK primeiro (exceto para ACKs)
        if (recv_msg.type != MSG_ACK)
        {
            protocol_send_ack_for_message(ctx->protocol, &recv_msg, &rover_addr);
        }

        // Procurar handler apropriado
        int handled = 0;
        for (int i = 0; i < ctx->handler_count; i++)
        {
            if (ctx->handlers[i].msg_type == recv_msg.type)
            {

                MothershipHandlerContext *hctx = mothership_handler_context_create(
                    ctx->protocol, ctx->rover_mgr, ctx->mission_mgr);

                ctx->handlers[i].handler(hctx, &recv_msg, &rover_addr);

                handled = 1;
                break;
            }
        }

        if (!handled)
        {
            printf("[Nave-Mãe] Mensagem não tratada (tipo %d)\n", recv_msg.type);
        }
    }
}