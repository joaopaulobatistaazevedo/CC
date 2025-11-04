#ifndef MOTHERSHIP_PROTOCOL_H
#define MOTHERSHIP_PROTOCOL_H

#include "mothership_transport.h"

#include <stdint.h>

// Configuração de ACK esperado
typedef struct
{
    uint8_t expected_ref_type;
    uint32_t expected_ref_id;
    int check_ref_id;
} AckConfig;

// Contexto do protocolo
typedef struct
{
    Transport *transport;
    int ack_timeout;
    int max_retries;
} ProtocolContext;

// Funções de protocolo
ProtocolContext *protocol_create(Transport *transport, int ack_timeout, int max_retries);

ProtocolContext *protocol_create_udp(uint16_t port, int ack_timeout, int max_retries);

int protocol_receive(ProtocolContext *pctx, Message *msg, struct sockaddr_in *sender, int timeout);

void protocol_destroy(ProtocolContext *ctx);

void protocol_send_ack_for_message(ProtocolContext *ctx, Message *msg,
                                   struct sockaddr_in *sender_addr);

int protocol_reliable_send(ProtocolContext *ctx, Message *msg,
                           struct sockaddr_in *dest_addr, AckConfig *ack_config);

#endif // MOTHERSHIP_PROTOCOL_H