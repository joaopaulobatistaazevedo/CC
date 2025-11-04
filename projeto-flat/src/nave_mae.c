#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include <sys/select.h>
#include <time.h>
#include "message_format.h"

#define NAVE_PORT 5000
#define MAX_ROVERS 10
#define TOTAL_MISSIONS 5
#define ACK_TIMEOUT 10
#define MAX_RETRIES 5

int sock;

// ==================== ESTRUTURAS ====================

typedef struct
{
    uint8_t id;
    uint8_t capabilities[MAX_ROVER_CAPS];
    uint8_t capability_count;
    struct sockaddr_in addr;
    int waiting;
    int registered;
} RoverInfo;

typedef struct
{
    uint8_t expected_ref_type;
    uint32_t expected_ref_id;
    int check_ref_id;
} AckConfig;

RoverInfo rovers[MAX_ROVERS] = {0};
int rover_count = 0;

AssignMissionMsg missions[TOTAL_MISSIONS] = {
    {.task = TASK_CAPTURE_IMAGES, .mission_id = 1, .duration_seconds = 30, .update_interval_seconds = 10, .location.target = {50, 30}, .param_count = 2, .params.capture = {.photo_count = 5, .resolution = 1080}, .priority = 1},
    {.task = TASK_MAP_ZONE, .mission_id = 2, .duration_seconds = 40, .update_interval_seconds = 10, .location.area = {{100, 50}, {120, 70}}, .param_count = 0, .priority = 2},
    {.task = TASK_COLLECT_SAMPLE, .mission_id = 3, .duration_seconds = 20, .update_interval_seconds = 10, .location.target = {75, 25}, .param_count = 2, .params.sample = {.sample_count = 3, .depth_cm = 10.0}, .priority = 3},
    {.task = TASK_MAP_ZONE, .mission_id = 4, .duration_seconds = 30, .update_interval_seconds = 5, .location.area = {{130, 60}, {160, 90}}, .param_count = 0, .priority = 0},
    {.task = TASK_CAPTURE_IMAGES, .mission_id = 5, .duration_seconds = 10, .update_interval_seconds = 3, .location.target = {95, 45}, .param_count = 2, .params.capture = {.photo_count = 3, .resolution = 720}, .priority = 1}};

int missions_assigned[TOTAL_MISSIONS] = {0};

// ==================== FUNÇÕES AUXILIARES ====================

void udp_send(Message *msg, struct sockaddr_in *addr)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)addr, sizeof(*addr));
}

RoverInfo *find_rover(uint8_t rover_id)
{
    for (int i = 0; i < rover_count; i++)
        if (rovers[i].id == rover_id && rovers[i].registered)
            return &rovers[i];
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

void register_rover(RoverInfo *r, uint8_t rover_id, uint8_t *caps, uint8_t cap_count, struct sockaddr_in addr)
{
    r->id = rover_id;
    memcpy(r->capabilities, caps, cap_count);
    r->capability_count = cap_count;
    r->addr = addr;
    r->registered = 1;
    r->waiting = 1;
    printf("[Nave-Mãe] Rover %u registado com %d capacidades\n", rover_id, cap_count);
}

// ==================== ENVIO DE ACKs ====================

void send_ack_for_message(Message *msg, struct sockaddr_in *sender_addr)
{
    Message ack_msg = {0};
    ack_msg.type = MSG_ACK;
    ack_msg.data.ack.ref_type = msg->type;

    // Extrair rover_id e ref_id baseado no tipo de mensagem
    switch (msg->type)
    {
    case MSG_REQUEST_MISSION:
        ack_msg.data.ack.rover_id = msg->data.request.rover_id;
        ack_msg.data.ack.ref_id = 0;
        break;
    case MSG_MISSION_PROGRESS:
        ack_msg.data.ack.rover_id = msg->data.progress.rover_id;
        ack_msg.data.ack.ref_id = msg->data.progress.mission_id;
        break;
    case MSG_MISSION_COMPLETE:
        ack_msg.data.ack.rover_id = msg->data.complete.rover_id;
        ack_msg.data.ack.ref_id = msg->data.complete.mission_id;
        break;
    case MSG_ACK:
        // ACKs não precisam de ACK
        return;
    default:
        return;
    }

    udp_send(&ack_msg, sender_addr);
    printf("[Nave-Mãe] ACK enviado para Rover %u (tipo %d, ref_id %u)\n",
           ack_msg.data.ack.rover_id, ack_msg.data.ack.ref_type, ack_msg.data.ack.ref_id);
}

// ==================== ENVIO CONFIÁVEL ====================

int reliable_send(Message *msg, struct sockaddr_in *dest_addr, AckConfig *ack_config)
{
    int retries = 0;
    time_t last_send_time = 0;
    int ack_received = 0;

    // Primeiro envio
    udp_send(msg, dest_addr);
    last_send_time = time(NULL);
    retries++;

    printf("[Nave-Mãe] Mensagem enviada (tipo %d), aguardando ACK...\n", msg->type);

    // Loop de espera e retransmissão
    while (!ack_received && retries <= MAX_RETRIES)
    {
        fd_set readfds;
        struct timeval tv;

        FD_ZERO(&readfds);
        FD_SET(sock, &readfds);

        // Calcular tempo restante
        time_t now = time(NULL);
        int elapsed = difftime(now, last_send_time);
        int remaining = ACK_TIMEOUT - elapsed;

        if (remaining <= 0)
        {
            if (retries < MAX_RETRIES)
            {
                udp_send(msg, dest_addr);
                retries++;
                last_send_time = time(NULL);
                printf("[Nave-Mãe] Reenvio da mensagem (tentativa %d/%d)\n",
                       retries, MAX_RETRIES);
                continue;
            }
            else
            {
                printf("[Nave-Mãe] Falha: ACK não recebido após %d tentativas\n", MAX_RETRIES);
                return 0;
            }
        }

        tv.tv_sec = remaining;
        tv.tv_usec = 0;

        int ready = select(sock + 1, &readfds, NULL, NULL, &tv);

        if (ready > 0)
        {
            Message recv_msg;
            struct sockaddr_in sender_addr;
            socklen_t sender_len = sizeof(sender_addr);

            ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                                 (struct sockaddr *)&sender_addr, &sender_len);

            if (n != sizeof(Message))
                continue;

            // Verificar se é do destinatário correto
            if (sender_addr.sin_addr.s_addr != dest_addr->sin_addr.s_addr ||
                sender_addr.sin_port != dest_addr->sin_port)
                continue;

            if (recv_msg.type == MSG_ACK)
            {
                int is_our_ack = (recv_msg.data.ack.ref_type == ack_config->expected_ref_type);

                if (ack_config->check_ref_id)
                {
                    is_our_ack = is_our_ack &&
                                 (recv_msg.data.ack.ref_id == ack_config->expected_ref_id);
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
                send_ack_for_message(&recv_msg, &sender_addr);
            }
        }
    }

    return ack_received;
}

// ==================== ATRIBUIÇÃO DE MISSÕES ====================

int assign_mission_to_rover(RoverInfo *r)
{
    if (!r->waiting)
        return 0;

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

        AckConfig ack_cfg = {
            .expected_ref_type = MSG_ASSIGN_MISSION,
            .expected_ref_id = m->mission_id,
            .check_ref_id = 1};

        if (reliable_send(&msg, &r->addr, &ack_cfg))
        {
            printf("[Nave-Mãe] Missão %u atribuída ao Rover %u (task %u, prioridade %u)\n",
                   m->mission_id, r->id, m->task, m->priority);
            missions_assigned[i] = 1;
            r->waiting = 0;
            return 1;
        }
        else
        {
            printf("[Nave-Mãe] ERRO: Falha ao atribuir missão %u ao Rover %u\n",
                   m->mission_id, r->id);
            return 0;
        }
    }

    printf("[Nave-Mãe] Nenhuma missão compatível disponível para Rover %u\n", r->id);
    return 0;
}

// ==================== PROCESSAMENTO DE MENSAGENS ====================

void process_request_mission(Message *msg, struct sockaddr_in rover_addr)
{
    uint8_t rover_id = msg->data.request.rover_id;
    uint8_t cap_count = msg->data.request.capability_count;

    RoverInfo *r = find_rover(rover_id);
    if (!r)
    {
        if (rover_count >= MAX_ROVERS)
        {
            printf("[Nave-Mãe] Limite de rovers atingido\n");
            return;
        }

        r = &rovers[rover_count++];
        register_rover(r, rover_id, msg->data.request.capabilities, cap_count, rover_addr);
    }
    else
    {
        // Rover já registado, atualizar endereço e estado
        r->addr = rover_addr;
        r->waiting = 1;
        printf("[Nave-Mãe] Rover %u solicitou nova missão\n", rover_id);
    }

    assign_mission_to_rover(r);
}

void process_progress(Message *msg)
{
    printf("[Nave-Mãe] Rover %u progresso missão %u: %u%%\n",
           msg->data.progress.rover_id, msg->data.progress.mission_id,
           msg->data.progress.progress_percent);
}

void process_complete(Message *msg)
{
    printf("[Nave-Mãe] Rover %u completou missão %u: %s\n",
           msg->data.complete.rover_id, msg->data.complete.mission_id,
           msg->data.complete.summary);

    RoverInfo *r = find_rover(msg->data.complete.rover_id);
    if (r)
        r->waiting = 1;
}

// ==================== MAIN ====================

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

        // SEMPRE enviar ACK primeiro (exceto para ACKs)
        if (recv_msg.type != MSG_ACK)
        {
            send_ack_for_message(&recv_msg, &rover_addr);
        }

        // Depois processar a mensagem
        switch (recv_msg.type)
        {
        case MSG_REQUEST_MISSION:
            process_request_mission(&recv_msg, rover_addr);
            break;
        case MSG_ACK:
            // ACKs são tratados internamente pelo reliable_send
            printf("[Nave-Mãe] ACK recebido do Rover %u (ref_type %d, ref_id %u)\n",
                   recv_msg.data.ack.rover_id, recv_msg.data.ack.ref_type,
                   recv_msg.data.ack.ref_id);
            break;
        case MSG_MISSION_PROGRESS:
            process_progress(&recv_msg);
            break;
        case MSG_MISSION_COMPLETE:
            process_complete(&recv_msg);
            break;
        default:
            printf("[Nave-Mãe] Mensagem desconhecida recebida\n");
            break;
        }
    }

    close(sock);
    return 0;
}