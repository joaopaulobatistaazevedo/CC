#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include <time.h>
#include "message_format.h"

#define NAVE_PORT 5000
#define MAX_ROVERS 10
#define TOTAL_MISSIONS 5
#define ACK_TIMEOUT 5
#define MAX_RETRIES 3

int sock;

// ======================== Estrutura do Rover ============================

typedef struct
{
    uint8_t id;
    uint8_t capabilities[MAX_ROVER_CAPS];
    uint8_t capability_count;
    struct sockaddr_in addr;
    int waiting;
    int registered;
} RoverInfo;

RoverInfo rovers[MAX_ROVERS] = {0};
int rover_count = 0;

// ======================== MISSÕES PREDEFINIDAS ============================

AssignMissionMsg missions[TOTAL_MISSIONS] = {
    {.task = TASK_CAPTURE_IMAGES, .mission_id = 1, .duration_seconds = 30, .update_interval_seconds = 10, .location.target = {50, 30}, .priority = 1},
    {.task = TASK_MAP_ZONE, .mission_id = 2, .duration_seconds = 40, .update_interval_seconds = 10, .location.area = {{100, 50}, {120, 70}}, .priority = 2},
    {.task = TASK_COLLECT_SAMPLE, .mission_id = 3, .duration_seconds = 20, .update_interval_seconds = 10, .location.target = {75, 25}, .priority = 3},
    {.task = TASK_MAP_ZONE, .mission_id = 4, .duration_seconds = 30, .update_interval_seconds = 5, .location.area = {{130, 60}, {160, 90}}, .priority = 0},
    {.task = TASK_CAPTURE_IMAGES, .mission_id = 5, .duration_seconds = 10, .update_interval_seconds = 3, .location.target = {95, 45}, .priority = 1}};

int missions_assigned[TOTAL_MISSIONS] = {0};

// ======================== Missões pendentes (ACK) ============================

typedef struct
{
    AssignMissionMsg mission;
    uint8_t rover_id;
    time_t timestamp;
    int ack_received;
    int retries;
    struct sockaddr_in addr;
} PendingMission;

PendingMission pending_missions[MAX_ROVERS] = {0};

// ======================== Funções Auxiliares ============================

void udp_send(Message *msg, struct sockaddr_in *addr)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)addr, sizeof(*addr));
}

RoverInfo *find_rover(uint8_t rover_id)
{
    for (int i = 0; i < rover_count; i++)
    {
        if (rovers[i].id == rover_id && rovers[i].registered)
            return &rovers[i];
    }
    return NULL;
}

int rover_has_capability(RoverInfo *r, uint8_t cap)
{
    for (int i = 0; i < r->capability_count; i++)
        if (r->capabilities[i] == cap)
            return 1;
    return 0;
}

int rover_meets_requirements(RoverInfo *r, MissionTask task)
{
    for (int i = 0; i < (int)(sizeof(mission_requirements) / sizeof(MissionRequirements)); i++)
    {
        if (mission_requirements[i].task == task)
        {
            for (int j = 0; j < mission_requirements[i].required_count; j++)
                if (!rover_has_capability(r, mission_requirements[i].required_caps[j]))
                    return 0;
            return 1;
        }
    }
    return 0;
}

int remove_duplicates(uint8_t *caps, int count)
{
    int unique = 0;
    for (int i = 0; i < count; i++)
    {
        int duplicate = 0;
        for (int j = 0; j < unique; j++)
            if (caps[i] == caps[j])
                duplicate = 1;
        if (!duplicate)
            caps[unique++] = caps[i];
    }
    return unique;
}

void assign_mission_to_rover(RoverInfo *r)
{
    if (!r->waiting)
        return;

    for (int i = 0; i < TOTAL_MISSIONS; i++)
    {
        if (missions_assigned[i])
            continue;

        AssignMissionMsg *m = &missions[i];
        if (!rover_meets_requirements(r, m->task))
            continue;

        Message msg = {0};
        msg.type = MSG_ASSIGN_MISSION;
        msg.data.assign = *m;

        udp_send(&msg, &r->addr);
        printf("[Nave-Mãe] Missão %u atribuída ao Rover %u (task %u, prioridade %u)\n",
               m->mission_id, r->id, m->task, m->priority);

        missions_assigned[i] = 1;
        r->waiting = 0;

        // Registar pendência de ACK
        for (int j = 0; j < MAX_ROVERS; j++)
        {
            if (pending_missions[j].ack_received == 0 && pending_missions[j].rover_id == 0)
            {
                pending_missions[j].mission = *m;
                pending_missions[j].rover_id = r->id;
                pending_missions[j].timestamp = time(NULL);
                pending_missions[j].ack_received = 0;
                pending_missions[j].addr = r->addr;
                break;
            }
        }
        return;
    }

    printf("[Nave-Mãe] Nenhuma missão compatível disponível para Rover %u\n", r->id);
    r->waiting = 1;
}

// void try_assign_missions(void)
// {
//     for (int i = 0; i < rover_count; i++)
//         if (rovers[i].waiting && rovers[i].registered)
//             assign_mission_to_rover(&rovers[i]);
// }

// ======================== MAIN ==============================

int main(void)
{
    sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (sock < 0)
    {
        perror("socket");
        return 1;
    }

    struct sockaddr_in nave_addr = {0};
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
        // =================== Reenvio de missões pendentes ===================
        time_t now = time(NULL);
        for (int i = 0; i < MAX_ROVERS; i++)
        {
            if (!pending_missions[i].ack_received && pending_missions[i].rover_id != 0)
            {
                if (difftime(now, pending_missions[i].timestamp) >= ACK_TIMEOUT)
                {

                    if (pending_missions[i].retries >= MAX_RETRIES)
                    {
                        printf("[Nave-Mãe] Missão %u falhou para Rover %u depois de %d tentativas\n",
                               pending_missions[i].mission.mission_id,
                               pending_missions[i].rover_id,
                               pending_missions[i].retries);

                        // Tentar outro rover compatível
                        int reassigned = 0;
                        for (int j = 0; j < rover_count; j++)
                        {
                            RoverInfo *r = &rovers[j];
                            if (r->waiting && rover_meets_requirements(r, pending_missions[i].mission.task))
                            {
                                Message msg = {0};
                                msg.type = MSG_ASSIGN_MISSION;
                                msg.data.assign = pending_missions[i].mission;
                                udp_send(&msg, &r->addr);

                                pending_missions[i].rover_id = r->id;
                                pending_missions[i].addr = r->addr;
                                pending_missions[i].timestamp = now;
                                pending_missions[i].retries = 1;
                                r->waiting = 0;

                                printf("[Nave-Mãe] Missão %u reassigned ao Rover %u\n",
                                       pending_missions[i].mission.mission_id, r->id);
                                reassigned = 1;
                                break;
                            }
                        }

                        // Se não houver rover alternativo, liberar slot
                        if (!reassigned)
                        {
                            RoverInfo *old = find_rover(pending_missions[i].rover_id);
                            if (old)
                                old->waiting = 1;
                            pending_missions[i].rover_id = 0;
                        }

                        continue;
                    }

                    // Reenvio para o mesmo rover
                    Message msg = {0};
                    msg.type = MSG_ASSIGN_MISSION;
                    msg.data.assign = pending_missions[i].mission;
                    udp_send(&msg, &pending_missions[i].addr);
                    pending_missions[i].timestamp = now;
                    pending_missions[i].retries++;
                    printf("[Nave-Mãe] Reenvio da missão %u para Rover %u (tentativa %d)\n",
                           pending_missions[i].mission.mission_id,
                           pending_missions[i].rover_id,
                           pending_missions[i].retries);
                }
            }
        }

        // =================== Receber mensagens ===================
        ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                             (struct sockaddr *)&rover_addr, &addr_len);
        if (n < 0)
        {
            perror("recvfrom");
            continue;
        }

        if (n != sizeof(Message))
        {
            printf("[Nave-Mãe] Mensagem com tamanho inválido (%zd bytes)\n", n);
            continue;
        }

        if (recv_msg.type == MSG_REQUEST_MISSION)
        {
            uint8_t rover_id = recv_msg.data.request.rover_id;
            uint8_t cap_count = recv_msg.data.request.capability_count;

            if (cap_count > MAX_ROVER_CAPS)
            {
                printf("[Nave-Mãe] Rover %u com número inválido de capacidades\n", rover_id);
                continue;
            }

            RoverInfo *r = find_rover(rover_id);
            if (!r)
            {
                if (rover_count >= MAX_ROVERS)
                {
                    printf("[Nave-Mãe] Limite de rovers atingido\n");
                    continue;
                }
                r = &rovers[rover_count++];
                r->id = rover_id;

                uint8_t temp_caps[MAX_ROVER_CAPS];
                memcpy(temp_caps, recv_msg.data.request.capabilities, cap_count);
                cap_count = remove_duplicates(temp_caps, cap_count);

                memcpy(r->capabilities, temp_caps, cap_count);
                r->capability_count = cap_count;
                r->registered = 1;

                printf("[Nave-Mãe] Rover %u registado com %d capacidades\n", rover_id, cap_count);
            }

            r->addr = rover_addr;
            r->waiting = 1;

            assign_mission_to_rover(r);
        }
        else if (recv_msg.type == MSG_ACK)
        {
            printf("[Nave-Mãe] ACK recebido do Rover %u para missão %u\n",
                   recv_msg.data.ack.rover_id, recv_msg.data.ack.ref_id);

            // marcar pendência como resolvida
            for (int i = 0; i < MAX_ROVERS; i++)
            {
                if (pending_missions[i].rover_id == recv_msg.data.ack.rover_id &&
                    pending_missions[i].mission.mission_id == recv_msg.data.ack.ref_id)
                {
                    pending_missions[i].ack_received = 1;
                    pending_missions[i].rover_id = 0; // limpar slot
                    break;
                }
            }
        }
        else if (recv_msg.type == MSG_MISSION_PROGRESS)
        {
            printf("[Nave-Mãe] Rover %u progresso missão %u: %u%%\n",
                   recv_msg.data.progress.rover_id, recv_msg.data.progress.mission_id,
                   recv_msg.data.progress.progress_percent);
        }
        else if (recv_msg.type == MSG_MISSION_COMPLETE)
        {
            printf("[Nave-Mãe] Rover %u completou missão %u: %s\n",
                   recv_msg.data.complete.rover_id, recv_msg.data.complete.mission_id,
                   recv_msg.data.complete.summary);

            RoverInfo *r = find_rover(recv_msg.data.complete.rover_id);
            if (r)
                r->waiting = 1;
        }
    }

    close(sock);
    return 0;
}
