#include "rover_protocol.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

ProtocolContext *protocol_create(Transport *transport, uint8_t rover_id,
                                 struct sockaddr_in remote_addr,
                                 int ack_timeout, int max_retries)
{
    ProtocolContext *ctx = (ProtocolContext *)malloc(sizeof(ProtocolContext));
    if (!ctx)
        return NULL;

    ctx->transport = transport;
    ctx->rover_id = rover_id;
    ctx->remote_addr = remote_addr;
    ctx->ack_timeout = ack_timeout;
    ctx->max_retries = max_retries;

    return ctx;
}


void protocol_destroy(ProtocolContext *ctx)
{
    free(ctx);
}

int protocol_reliable_send(ProtocolContext *ctx, Message *msg, AckConfig *ack_config)
{
    int retries = 0;
    time_t last_send_time = 0;
    int ack_received = 0;

    ctx->transport->ops.send(ctx->transport, msg);
    last_send_time = time(NULL);
    retries++;

    printf("[Rover %d] Mensagem enviada (tipo %d), aguardando ACK...\n",
           ctx->rover_id, msg->type);

    while (!ack_received && retries <= ctx->max_retries)
    {
        time_t now = time(NULL);
        int elapsed = difftime(now, last_send_time);
        int remaining = ctx->ack_timeout - elapsed;

        if (remaining <= 0)
        {
            if (retries < ctx->max_retries)
            {
                ctx->transport->ops.send(ctx->transport, msg);
                retries++;
                last_send_time = time(NULL);
                printf("[Rover %d] Reenvio da mensagem (%d/%d)\n",
                       ctx->rover_id, retries, ctx->max_retries);
                continue;
            }
            else
            {
                printf("[Rover %d] Falha: ACK não recebido após %d tentativas\n",
                       ctx->rover_id, ctx->max_retries);
                return 0;
            }
        }

        Message recv_msg;
        struct sockaddr_in sender_addr;

        int received = ctx->transport->ops.receive(ctx->transport, &recv_msg,
                                                   &sender_addr, remaining);

        if (received)
        {
            if (sender_addr.sin_addr.s_addr != ctx->remote_addr.sin_addr.s_addr ||
                sender_addr.sin_port != ctx->remote_addr.sin_port)
            {
                printf("[Rover %d] Ignorando mensagem de endereço desconhecido\n",
                       ctx->rover_id);
                continue;
            }

            if (recv_msg.type == MSG_ACK)
            {
                int is_our_ack = (recv_msg.payload.ack.ref_type == ack_config->expected_ref_type);

                if (ack_config->check_ref_id)
                {
                    is_our_ack = is_our_ack &&
                                 (recv_msg.payload.ack.ref_id == ack_config->expected_ref_id);
                }

                if (is_our_ack)
                {
                    ack_received = 1;
                    printf("[Rover %d] ACK recebido com sucesso!\n", ctx->rover_id);
                }
            }
        }
    }

    return ack_received;
}

int protocol_send_request_mission(ProtocolContext *ctx, uint8_t *caps, int cap_count)
{
    Message msg = {0};
    msg.type = MSG_REQUEST_MISSION;
    msg.payload.request.rover_id = ctx->rover_id;
    msg.payload.request.status = STATUS_READY;
    msg.payload.request.capability_count = cap_count;
    memcpy(msg.payload.request.capabilities, caps, cap_count);

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_REQUEST_MISSION,
        .check_ref_id = 0};

    return protocol_reliable_send(ctx, &msg, &ack_cfg);
}

void protocol_send_ack(ProtocolContext *ctx, uint32_t mission_id)
{
    Message msg = {0};
    msg.type = MSG_ACK;
    msg.payload.ack.rover_id = ctx->rover_id;
    msg.payload.ack.ref_type = MSG_ASSIGN_MISSION;
    msg.payload.ack.ref_id = mission_id;

    ctx->transport->ops.send(ctx->transport, &msg);
    printf("[Rover %d] ACK enviado para missão %u\n", ctx->rover_id, mission_id);
}

int protocol_send_progress(ProtocolContext *ctx, uint32_t mission_id, uint8_t percent)
{
    Message msg = {0};
    msg.type = MSG_MISSION_PROGRESS;
    msg.payload.progress.rover_id = ctx->rover_id;
    msg.mission_id = mission_id;
    msg.payload.progress.progress_percent = percent;
    msg.payload.progress.status = STATUS_BUSY;

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_MISSION_PROGRESS,
        .expected_ref_id = mission_id,
        .check_ref_id = 1};

    return protocol_reliable_send(ctx, &msg, &ack_cfg);
}

int protocol_send_complete(ProtocolContext *ctx, uint32_t mission_id)
{
    Message msg = {0};
    msg.type = MSG_MISSION_COMPLETE;
    msg.payload.complete.rover_id = ctx->rover_id;
    msg.mission_id = mission_id;
    msg.payload.complete.result = 0;
    strcpy(msg.payload.complete.summary, "Missão concluída com sucesso!");

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_MISSION_COMPLETE,
        .expected_ref_id = mission_id,
        .check_ref_id = 1};

    return protocol_reliable_send(ctx, &msg, &ack_cfg);
}