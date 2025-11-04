#include "mothership_transport.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include <sys/select.h>

// ======================== UDP Transport Implementation ========================

static int udp_init(Transport *transport, uint16_t local_port)
{
    UdpTransportData *data = (UdpTransportData *)transport->private_data;

    data->sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (data->sock < 0)
    {
        perror("socket");
        return -1;
    }

    struct sockaddr_in local_addr = {0};
    local_addr.sin_family = AF_INET;
    local_addr.sin_port = htons(local_port);
    local_addr.sin_addr.s_addr = INADDR_ANY;

    if (bind(data->sock, (struct sockaddr *)&local_addr, sizeof(local_addr)) < 0)
    {
        perror("bind");
        close(data->sock);
        return 0;
    }

    return 1;
}

static int udp_send(Transport *transport, Message *msg, struct sockaddr_in *dest)
{
    UdpTransportData *data = (UdpTransportData *)transport->private_data;

    ssize_t sent = sendto(data->sock, msg, sizeof(Message), 0,
                          (struct sockaddr *)dest, sizeof(*dest));

    return (sent == sizeof(Message)) ? 1 : 0;
}

static int udp_receive(Transport *transport, Message *msg, struct sockaddr_in *sender, int timeout_sec)
{
    UdpTransportData *data = (UdpTransportData *)transport->private_data;

    fd_set readfds;
    struct timeval tv;

    FD_ZERO(&readfds);
    FD_SET(data->sock, &readfds);

    if (timeout_sec >= 0)
    {
        tv.tv_sec = timeout_sec;
        tv.tv_usec = 0;
    }

    int ready = select(data->sock + 1, &readfds, NULL, NULL,
                       timeout_sec >= 0 ? &tv : NULL);

    if (ready < 0)
    {
        perror("select");
        return -1;
    }
    if (ready == 0)
    {
        return 0; // timeout
    }

    socklen_t sender_len = sizeof(*sender);
    ssize_t n = recvfrom(data->sock, msg, sizeof(Message), 0,
                         (struct sockaddr *)sender, &sender_len);

    if (n != sizeof(Message))
    {
        return 0;
    }

    return 1;
}

static void udp_destroy(Transport *transport)
{
    UdpTransportData *data = (UdpTransportData *)transport->private_data;
    if (data->sock >= 0)
    {
        close(data->sock);
    }
    free(data);
    free(transport);
}

// ======================== Factory Function ========================

Transport *transport_udp_create(void)
{
    Transport *transport = (Transport *)malloc(sizeof(Transport));
    if (!transport)
    {
        return NULL;
    }

    UdpTransportData *data = (UdpTransportData *)malloc(sizeof(UdpTransportData));
    if (!data)
    {
        free(transport);
        return NULL;
    }

    data->sock = -1;

    transport->ops.init = udp_init;
    transport->ops.send = udp_send;
    transport->ops.receive = udp_receive;
    transport->ops.destroy = udp_destroy;
    transport->private_data = data;

    return transport;
}