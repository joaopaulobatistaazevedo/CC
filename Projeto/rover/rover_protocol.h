#ifndef ROVER_PROTOCOL_H
#define ROVER_PROTOCOL_H

#include "message_format.h"
#include "rover_transport.h"
#include <stdint.h>

// Configuração de ACK esperado
typedef struct {
    uint8_t expected_ref_type;
    uint32_t expected_ref_id;
    int check_ref_id;
} AckConfig;

// Contexto do protocolo
typedef struct {
    Transport *transport;
    uint8_t rover_id;
    struct sockaddr_in remote_addr;
    int ack_timeout;
    int max_retries;
} ProtocolContext;

// Funções de protocolo
ProtocolContext* protocol_create(Transport *transport, uint8_t rover_id,
                                 struct sockaddr_in remote_addr,
                                 int ack_timeout, int max_retries);

void protocol_destroy(ProtocolContext *ctx);

int protocol_reliable_send(ProtocolContext *ctx, Message *msg, AckConfig *ack_config);

int protocol_send_request_mission(ProtocolContext *ctx, uint8_t *caps, int cap_count);

void protocol_send_ack(ProtocolContext *ctx, uint32_t mission_id);

int protocol_send_progress(ProtocolContext *ctx, uint32_t mission_id, uint8_t percent);

int protocol_send_complete(ProtocolContext *ctx, uint32_t mission_id);

#endif // ROVER_PROTOCOL_H