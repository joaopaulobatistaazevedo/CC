#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include "message_format.h"

#define NAVE_PORT 5000
#define MAX_ROVERS 10

int sock;
struct sockaddr_in rover_addrs[MAX_ROVERS];
uint8_t rover_count = 0;

typedef struct
{
    uint32_t mission_id;
    uint8_t task;
    uint8_t priority;
    uint16_t duration_seconds;
    uint16_t update_interval_seconds;
} Mission;

Mission missions[] = {
    {1, TASK_CAPTURE_IMAGES, 1, 300, 60},
    {2, TASK_MAP_ZONE, 2, 400, 120},
    {3, TASK_COLLECT_SAMPLE, 1, 200, 60}};

int mission_index = 0;

// ======================== Funções ============================

void udp_send(Message *msg, struct sockaddr_in *addr)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)addr, sizeof(*addr));
}

void assign_mission_to_rover(uint8_t rover_id, struct sockaddr_in *addr)
{
    if (mission_index >= sizeof(missions) / sizeof(Mission))
    {
        printf("Sem mais missões para atribuir.\n");
        return;
    }

    Mission *m = &missions[mission_index];
    mission_index++;

    Message msg;
    msg.type = MSG_ASSIGN_MISSION;
    msg.data.assign.mission_id = m->mission_id;
    msg.data.assign.task = m->task;
    msg.data.assign.priority = m->priority;
    msg.data.assign.duration_seconds = m->duration_seconds;
    msg.data.assign.update_interval_seconds = m->update_interval_seconds;
    msg.data.assign.area.p1.x = 100; // exemplo fixo
    msg.data.assign.area.p1.y = 50;
    msg.data.assign.area.p2.x = 120;
    msg.data.assign.area.p2.y = 70;

    udp_send(&msg, addr);
    printf("[Nave-Mãe] Missão %u atribuída ao Rover %u\n", m->mission_id, rover_id);
}

// ======================== Main ==============================

int main()
{
    sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (sock < 0)
    {
        perror("socket");
        return 1;
    }

    struct sockaddr_in nave_addr;
    nave_addr.sin_family = AF_INET;
    nave_addr.sin_port = htons(NAVE_PORT);
    nave_addr.sin_addr.s_addr = INADDR_ANY;

    if (bind(sock, (struct sockaddr *)&nave_addr, sizeof(nave_addr)) < 0)
    {
        perror("bind");
        return 1;
    }

    printf("[Nave-Mãe] Servidor iniciado na porta %d\n", NAVE_PORT);

    Message recv_msg;
    socklen_t addr_len = sizeof(struct sockaddr_in);
    struct sockaddr_in rover_addr;

    while (1)
    {
        ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                             (struct sockaddr *)&rover_addr, &addr_len);
        if (n < 0)
        {
            perror("recvfrom");
            continue;
        }

        if (recv_msg.type == MSG_REQUEST_MISSION)
        {
            uint8_t rover_id = recv_msg.data.request.rover_id;

            // guarda endereço do rover (para futuros ACKs)
            rover_addrs[rover_count++] = rover_addr;

            printf("[Nave-Mãe] REQUEST_MISSION recebido do Rover %u\n", rover_id);

            assign_mission_to_rover(rover_id, &rover_addr);
        }
        else if (recv_msg.type == MSG_ACK)
        {
            printf("[Nave-Mãe] ACK recebido do Rover %u para missão %u\n",
                   recv_msg.data.ack.rover_id,
                   recv_msg.data.ack.ref_id);
        }
        else if (recv_msg.type == MSG_MISSION_PROGRESS)
        {
            printf("[Nave-Mãe] Rover %u progresso missão %u: %u%%\n",
                   recv_msg.data.progress.rover_id,
                   recv_msg.data.progress.mission_id,
                   recv_msg.data.progress.progress_percent);
        }
        else if (recv_msg.type == MSG_MISSION_COMPLETE)
        {
            printf("[Nave-Mãe] Rover %u completou missão %u: %s\n",
                   recv_msg.data.complete.rover_id,
                   recv_msg.data.complete.mission_id,
                   recv_msg.data.complete.summary);
        }
    }

    close(sock);
    return 0;
}
