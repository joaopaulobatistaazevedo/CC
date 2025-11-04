#include "rover.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <strings.h>
#include <arpa/inet.h>

uint8_t parse_capability(const char *cap_name)
{
    if (strcasecmp(cap_name, "CAMERA") == 0 || strcmp(cap_name, "0") == 0)
        return CAP_CAMERA;
    if (strcasecmp(cap_name, "DRILL") == 0 || strcmp(cap_name, "1") == 0)
        return CAP_DRILL;
    if (strcasecmp(cap_name, "ANALYSIS") == 0 || strcmp(cap_name, "2") == 0)
        return CAP_ANALYSIS_UNIT;
    if (strcasecmp(cap_name, "WEATHER") == 0 || strcmp(cap_name, "3") == 0)
        return CAP_WEATHER_SENSOR;
    return 0xFF;
}

RoverContext *rover_create(uint8_t rover_id, uint16_t rover_port,
                           uint8_t *caps, int cap_count,
                           const char *mothership_ip, uint16_t mothership_port)
{
    RoverContext *ctx = (RoverContext *)malloc(sizeof(RoverContext));
    if (!ctx)
        return NULL;

    ctx->rover_id = rover_id;
    ctx->rover_port = rover_port;
    ctx->capability_count = cap_count;
    memcpy(ctx->capabilities, caps, cap_count);
    ctx->handler_count = 0;
    ctx->running = 1;

    // Criar transporte
    ctx->transport = transport_udp_create(mothership_ip, mothership_port);
    if (!ctx->transport)
    {
        free(ctx);
        return NULL;
    }

    // Inicializar transporte
    if (!ctx->transport->ops.init(ctx->transport, rover_port))
    {
        ctx->transport->ops.destroy(ctx->transport);
        free(ctx);
        return NULL;
    }

    // Configurar endereço remoto
    ctx->remote_addr.sin_family = AF_INET;
    ctx->remote_addr.sin_port = htons(mothership_port);
    inet_pton(AF_INET, mothership_ip, &ctx->remote_addr.sin_addr);

    // Criar contexto de protocolo
    ctx->protocol = protocol_create(ctx->transport, rover_id, ctx->remote_addr, 10, 5);
    if (!ctx->protocol)
    {
        ctx->transport->ops.destroy(ctx->transport);
        free(ctx);
        return NULL;
    }

    return ctx;
}

void rover_destroy(RoverContext *ctx)
{
    if (!ctx)
        return;

    if (ctx->protocol)
    {
        protocol_destroy(ctx->protocol);
    }

    if (ctx->transport)
    {
        ctx->transport->ops.destroy(ctx->transport);
    }

    free(ctx);
}

void rover_register_handler(RoverContext *ctx, uint8_t msg_type, MessageHandler handler)
{
    if (ctx->handler_count >= MAX_HANDLERS)
    {
        printf("[Rover %d] ERRO: Limite de handlers atingido\n", ctx->rover_id);
        return;
    }

    ctx->handlers[ctx->handler_count].msg_type = msg_type;
    ctx->handlers[ctx->handler_count].handler = handler;
    ctx->handler_count++;
}

void rover_run(RoverContext *ctx)
{
    printf("[Rover %d] Capacidades registadas: ", ctx->rover_id);
    for (int i = 0; i < ctx->capability_count; i++)
        printf("%d ", ctx->capabilities[i]);
    printf("\n");

    // Enviar primeiro pedido de missão
    if (!protocol_send_request_mission(ctx->protocol, ctx->capabilities,
                                       ctx->capability_count))
    {
        printf("[Rover %d] ERRO: Não foi possível registar com a nave\n", ctx->rover_id);
        return;
    }

    printf("[Rover %d] Registo bem-sucedido! A aguardar missão...\n", ctx->rover_id);

    // Loop principal
    while (ctx->running)
    {
        Message recv_msg;
        struct sockaddr_in sender_addr;

        // Receber mensagens (sem timeout - bloqueante)
        int received = ctx->transport->ops.receive(ctx->transport, &recv_msg,
                                                   &sender_addr, -1);

        if (!received)
            continue;

        // Verificar origem
        if (sender_addr.sin_addr.s_addr != ctx->remote_addr.sin_addr.s_addr ||
            sender_addr.sin_port != ctx->remote_addr.sin_port)
        {
            printf("[Rover %d] Ignorando mensagem de endereço desconhecido\n",
                   ctx->rover_id);
            continue;
        }

        // Procurar handler apropriado
        int handled = 0;
        for (int i = 0; i < ctx->handler_count; i++)
        {
            if (ctx->handlers[i].msg_type == recv_msg.type)
            {

                RoverHandlerContext hctx = {
                    .protocol = ctx->protocol,
                    .rover_id = ctx->rover_id,
                    .capabilities = ctx->capabilities,
                    .capability_count = ctx->capability_count};

                ctx->handlers[i].handler(&hctx, &recv_msg);
                handled = 1;
                break;
            }
        }

        if (!handled)
        {
            printf("[Rover %d] Mensagem não tratada (tipo %d)\n",
                   ctx->rover_id, recv_msg.type);
        }
    }
}