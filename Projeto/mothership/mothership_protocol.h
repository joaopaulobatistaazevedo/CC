#ifndef MOTHERSHIP_PROTOCOL_H
#define MOTHERSHIP_PROTOCOL_H

#include "mothership_transport.h"

#include <stdint.h>

// Configuração de ACK esperado
typedef struct AckConfig AckConfig;

// Contexto do protocolo
typedef struct ProtocolContext ProtocolContext;

// Funções de protocolo
ProtocolContext *protocol_create(Transport *transport, int ack_timeout, int max_retries);

AckConfig protocol_create_ack(MessageType expected_type,
                              uint32_t expected_id,
                              int check_ref_id);

ProtocolContext *protocol_create_udp(uint16_t port, int ack_timeout, int max_retries);

int protocol_receive(ProtocolContext *pctx, Message *msg, struct sockaddr_in *sender, int timeout);

void protocol_destroy(ProtocolContext *ctx);

void protocol_send_ack_for_message(ProtocolContext *ctx, Message *msg,
                                   struct sockaddr_in *sender_addr);

int protocol_reliable_send(ProtocolContext *ctx, Message *msg,
                           struct sockaddr_in *dest_addr);

#endif // MOTHERSHIP_PROTOCOL_H