#ifndef MOTHERSHIP_TRANSPORT_H
#define MOTHERSHIP_TRANSPORT_H

#include "message_format.h"
#include <stdint.h>
#include <sys/socket.h>
#include <netinet/in.h>

// Abstração da camada de transporte para a nave-mãe
typedef struct Transport Transport;

typedef struct
{
    int (*init)(Transport *transport, uint16_t local_port);
    int (*send)(Transport *transport, Message *msg, struct sockaddr_in *dest);
    int (*receive)(Transport *transport, Message *msg, struct sockaddr_in *sender, int timeout_sec);
    void (*destroy)(Transport *transport);
} TransportOps;

struct Transport
{
    TransportOps ops;
    void *private_data;
};

// Implementação UDP
typedef struct
{
    int sock;
} UdpTransportData;

// Funções para criar transporte UDP
Transport *transport_udp_create(void);

#endif // MOTHERSHIP_TRANSPORT_H