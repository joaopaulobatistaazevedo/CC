#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include "message_format.h"

#define MAX_CAPS 5
#define REQUEST_INTERVAL 5 // segundos entre cada request

int sock;
struct sockaddr_in nave_addr;
uint8_t ROVER_ID;
uint16_t ROVER_PORT;

// ======================== Funções ============================

uint8_t parse_capability(const char *cap_name)
{
    if (strcasecmp(cap_name, "CAMERA") == 0 || strcmp(cap_name, "0") == 0)
        return CAP_CAMERA;
    if (strcasecmp(cap_name, "DRILL") == 0 || strcmp(cap_name, "1") == 0)
        return CAP_DRILL;
    if (strcasecmp(cap_name, "ANALYSIS") == 0 || strcmp(cap_name, "2") == 0)
        return CAP_ANALYSIS_UNIT;
    if (strcasecmp(cap_name, "WEATHER") == 0 || strcmp(cap_name, "3") == 0)
        return CAP_WEATHER_SENSOR;
    return 0xFF;
}

void udp_send(Message *msg)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)&nave_addr, sizeof(nave_addr));
}

void send_request_mission(uint8_t *caps, int cap_count)
{
    Message msg = {0};
    msg.type = MSG_REQUEST_MISSION;
    msg.data.request.rover_id = ROVER_ID;
    msg.data.request.status = STATUS_READY;
    msg.data.request.capability_count = cap_count;
    memcpy(msg.data.request.capabilities, caps, cap_count);

    udp_send(&msg);
    printf("[Rover %d] Pedido de missão enviado\n", ROVER_ID);
}

void send_ack(uint32_t mission_id)
{
    Message msg = {0};
    msg.type = MSG_ACK;
    msg.data.ack.rover_id = ROVER_ID;
    msg.data.ack.ref_type = MSG_ASSIGN_MISSION;
    msg.data.ack.ref_id = mission_id;

    udp_send(&msg);
    printf("[Rover %d] ACK enviado para missão %u\n", ROVER_ID, mission_id);
}

void send_progress(uint32_t mission_id, uint8_t percent)
{
    Message msg = {0};
    msg.type = MSG_MISSION_PROGRESS;
    msg.data.progress.rover_id = ROVER_ID;
    msg.data.progress.mission_id = mission_id;
    msg.data.progress.progress_percent = percent;
    msg.data.progress.status = STATUS_BUSY;

    udp_send(&msg);
}

void send_complete(uint32_t mission_id)
{
    Message msg = {0};
    msg.type = MSG_MISSION_COMPLETE;
    msg.data.complete.rover_id = ROVER_ID;
    msg.data.complete.mission_id = mission_id;
    msg.data.complete.result = 0;
    strcpy(msg.data.complete.summary, "Missão concluída com sucesso!");

    udp_send(&msg);
}

void execute_mission(AssignMissionMsg *assign)
{
    printf("[Rover %d] A executar missão %u (duração: %us, update: %us)...\n",
           ROVER_ID, assign->mission_id, assign->duration_seconds, assign->update_interval_seconds);

    // Calcula número de updates baseado nos intervalos
    int total_updates = assign->duration_seconds / assign->update_interval_seconds;
    if (total_updates == 0)
        total_updates = 1;

    for (int i = 0; i <= total_updates; i++)
    {
        uint8_t percent = (i * 100) / total_updates;
        send_progress(assign->mission_id, percent);

        if (i < total_updates)
        {
            sleep(assign->update_interval_seconds);
        }
    }

    send_complete(assign->mission_id);
    printf("[Rover %d] Missão %u concluída!\n", ROVER_ID, assign->mission_id);
}

// ======================== Inicialização ============================

int init_rover(uint16_t port)
{
    sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (sock < 0)
    {
        perror("socket");
        return 0;
    }

    struct sockaddr_in rover_addr = {0};
    rover_addr.sin_family = AF_INET;
    rover_addr.sin_port = htons(port);
    rover_addr.sin_addr.s_addr = INADDR_ANY;

    if (bind(sock, (struct sockaddr *)&rover_addr, sizeof(rover_addr)) < 0)
    {
        perror("bind");
        return 0;
    }

    nave_addr.sin_family = AF_INET;
    nave_addr.sin_port = htons(5000);
    inet_pton(AF_INET, "127.0.0.1", &nave_addr.sin_addr);

    return 1;
}

// ======================== Main ================================

int main(int argc, char *argv[])
{
    if (argc < 4)
    {
        printf("Uso: %s <ROVER_ID> <PORTA> <CAP1> [CAP2] ... [CAP%d]\n", argv[0], MAX_CAPS);
        printf("Capacidades: 0=CAMERA, 1=DRILL, 2=ANALYSIS, 3=WEATHER\n");
        printf("           ou CAMERA, DRILL, ANALYSIS, WEATHER\n");
        return 1;
    }

    ROVER_ID = atoi(argv[1]);
    ROVER_PORT = atoi(argv[2]);
    int num_caps = argc - 3;

    if (num_caps > MAX_CAPS)
    {
        printf("Erro: máximo de %d capacidades permitidas\n", MAX_CAPS);
        return 1;
    }

    uint8_t caps[MAX_CAPS];
    memset(caps, 0xFF, sizeof(caps));

    for (int i = 0; i < num_caps; i++)
    {
        uint8_t c = parse_capability(argv[i + 3]);
        if (c == 0xFF)
        {
            printf("Erro: capacidade inválida (%s)\n", argv[i + 3]);
            return 1;
        }
        caps[i] = c;
    }

    if (!init_rover(ROVER_PORT))
        return 1;

    printf("[Rover %d] Capacidades registadas: ", ROVER_ID);
    for (int i = 0; i < num_caps; i++)
        printf("%d ", caps[i]);
    printf("\n");

    send_request_mission(caps, num_caps);

    Message recv_msg;
    socklen_t addr_len = sizeof(nave_addr);

    while (1)
    {
        ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                             (struct sockaddr *)&nave_addr, &addr_len);
        if (n <= 0)
            continue;

        // Validação do tamanho
        if (n != sizeof(Message))
        {
            printf("[Rover %d] Mensagem inválida (tamanho %zd)\n", ROVER_ID, n);
            continue;
        }

        if (recv_msg.type == MSG_ASSIGN_MISSION)
        {

            if (nave_addr.sin_addr.s_addr != ((struct sockaddr_in *)&nave_addr)->sin_addr.s_addr ||
                nave_addr.sin_port != ((struct sockaddr_in *)&nave_addr)->sin_port)
            {
                printf("[Rover %d] Ignorando mensagem de endereço desconhecido.\n", ROVER_ID);
                continue;
            }

            send_ack(recv_msg.data.assign.mission_id);
            execute_mission(&recv_msg.data.assign);

            printf("[Rover %d] A aguardar nova missão...\n", ROVER_ID);
            send_request_mission(caps, num_caps);
        }
    }

    close(sock);
    return 0;
}