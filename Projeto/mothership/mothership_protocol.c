#include "mothership_protocol.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

// Configuração de ACK esperado
struct AckConfig
{
    uint8_t expected_ref_type;
    uint32_t expected_ref_id;
    int check_ref_id;
};

// Contexto do protocolo
struct ProtocolContext
{
    Transport *transport;
    int ack_timeout;
    int max_retries;
};

struct AckConfig protocol_create_ack(MessageType expected_type,
                                     uint32_t expected_id,
                                     int check_ref_id)
{
    struct AckConfig cfg;
    cfg.expected_ref_type = expected_type;
    cfg.expected_ref_id = expected_id;
    cfg.check_ref_id = check_ref_id;
    return cfg;
}

ProtocolContext *protocol_create_udp(uint16_t port, int ack_timeout, int max_retries)
{
    ProtocolContext *pctx = malloc(sizeof(ProtocolContext));
    if (!pctx)
        return NULL;

    pctx->transport = transport_udp_create();
    if (!pctx->transport)
    {
        free(pctx);
        return NULL;
    }

    if (!pctx->transport->ops.init(pctx->transport, port))
    {
        pctx->transport->ops.destroy(pctx->transport);
        free(pctx);
        return NULL;
    }

    pctx->ack_timeout = ack_timeout;
    pctx->max_retries = max_retries;
    return pctx;
}

int protocol_receive(ProtocolContext *pctx, Message *msg, struct sockaddr_in *sender, int timeout)
{
    return pctx->transport->ops.receive(pctx->transport, msg, sender, timeout);
}

void protocol_destroy(ProtocolContext *ctx)
{
    if (!ctx)
        return;

    if (ctx->transport)
    {
        ctx->transport->ops.destroy(ctx->transport);
        ctx->transport = NULL;
    }

    free(ctx);
}

void protocol_send_ack_for_message(ProtocolContext *ctx, Message *msg,
                                   struct sockaddr_in *sender_addr)
{
    Message ack_msg = {0};
    ack_msg.header.type = MSG_ACK;
    ack_msg.payload.ack.ref_type = msg->header.type;

    // Extrair rover_id e ref_id baseado no tipo de mensagem
    switch (msg->header.type)
    {
    case MSG_REQUEST_MISSION:
        ack_msg.payload.ack.rover_id = msg->payload.request.rover_id;
        ack_msg.payload.ack.ref_id = 0;
        break;
    case MSG_MISSION_PROGRESS:
        ack_msg.payload.ack.rover_id = msg->payload.progress.rover_id;
        ack_msg.payload.ack.ref_id = msg->header.mission_id;
        break;
    case MSG_MISSION_COMPLETE:
        ack_msg.payload.ack.rover_id = msg->payload.complete.rover_id;
        ack_msg.payload.ack.ref_id = msg->header.mission_id;
        break;
    case MSG_ACK:
        // ACKs não precisam de ACK
        return;
    default:
        return;
    }

    ctx->transport->ops.send(ctx->transport, &ack_msg, sender_addr);
    printf("[Nave-Mãe] ACK enviado para Rover %u (tipo %d, ref_id %u)\n",
           ack_msg.payload.ack.rover_id, ack_msg.payload.ack.ref_type, ack_msg.payload.ack.ref_id);
}

int protocol_reliable_send(ProtocolContext *ctx, Message *msg,
                           struct sockaddr_in *dest_addr)
{
    int retries = 0;
    time_t last_send_time = 0;
    int ack_received = 0;

    struct AckConfig ack_cfg;
    ack_cfg.expected_ref_type = MSG_ASSIGN_MISSION;           // ou o tipo correto da mensagem
    ack_cfg.expected_ref_id = msg->header.mission_id; // se tiver ID
    ack_cfg.check_ref_id = 1;

    // Primeiro envio
    ctx->transport->ops.send(ctx->transport, msg, dest_addr);
    last_send_time = time(NULL);
    retries++;

    printf("[Nave-Mãe] Mensagem enviada (tipo %d), aguardando ACK...\n", msg->header.type);

    // Loop de espera e retransmissão
    while (!ack_received && retries <= ctx->max_retries)
    {
        time_t now = time(NULL);
        int elapsed = difftime(now, last_send_time);
        int remaining = ctx->ack_timeout - elapsed;

        if (remaining <= 0)
        {
            if (retries < ctx->max_retries)
            {
                ctx->transport->ops.send(ctx->transport, msg, dest_addr);
                retries++;
                last_send_time = time(NULL);
                printf("[Nave-Mãe] Reenvio da mensagem (tentativa %d/%d)\n",
                       retries, ctx->max_retries);
                continue;
            }
            else
            {
                printf("[Nave-Mãe] Falha: ACK não recebido após %d tentativas\n",
                       ctx->max_retries);
                return 0;
            }
        }

        Message recv_msg;
        struct sockaddr_in sender_addr;

        int received = ctx->transport->ops.receive(ctx->transport, &recv_msg,
                                                   &sender_addr, remaining);

        if (received)
        {
            if (sender_addr.sin_addr.s_addr != dest_addr->sin_addr.s_addr ||
                sender_addr.sin_port != dest_addr->sin_port)
            {
                continue;
            }

            if (recv_msg.header.type == MSG_ACK)
            {
                int is_our_ack = (recv_msg.payload.ack.ref_type == ack_cfg.expected_ref_type);

                if (ack_cfg.check_ref_id)
                {
                    is_our_ack = is_our_ack &&
                                 (recv_msg.payload.ack.ref_id == ack_cfg.expected_ref_id);
                }

                if (is_our_ack)
                {
                    ack_received = 1;
                    printf("[Nave-Mãe] ACK recebido com sucesso!\n");
                }
            }
            else
            {
                // SE recebermos outra mensagem durante a espera - processar
                protocol_send_ack_for_message(ctx, &recv_msg, &sender_addr);
            }
        }
    }

    return ack_received;
}