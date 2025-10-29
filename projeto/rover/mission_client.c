#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include "message_format.h"

int sock;
struct sockaddr_in nave_addr;
uint8_t ROVER_ID;
uint16_t ROVER_PORT;

// ======================== Funções ============================
void udp_send(Message *msg)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)&nave_addr, sizeof(nave_addr));
}

void send_request_mission()
{
    Message request_msg;
    request_msg.type = MSG_REQUEST_MISSION;
    request_msg.data.request.seq = 1;
    request_msg.data.request.rover_id = ROVER_ID;
    request_msg.data.request.status = STATUS_READY;
    request_msg.data.request.capabilities[0] = TASK_CAPTURE_IMAGES;
    request_msg.data.request.capabilities[1] = TASK_MAP_ZONE;

    udp_send(&request_msg);
    printf("[Rover %d] REQUEST_MISSION enviado.\n", ROVER_ID);
}

void send_ack(uint32_t mission_id)
{
    Message ack_msg;
    ack_msg.type = MSG_ACK;
    ack_msg.data.ack.seq = mission_id;
    ack_msg.data.ack.ref_type = MSG_ASSIGN_MISSION;
    ack_msg.data.ack.ref_id = mission_id;
    ack_msg.data.ack.rover_id = ROVER_ID;
    udp_send(&ack_msg);
    printf("[Rover %d] ACK enviado para missão %u\n", ROVER_ID, mission_id);
}

void send_progress(AssignMissionMsg *assign, uint8_t progress)
{
    Message progress_msg;
    progress_msg.type = MSG_MISSION_PROGRESS;
    progress_msg.data.progress.seq = 1;
    progress_msg.data.progress.mission_id = assign->mission_id;
    progress_msg.data.progress.rover_id = ROVER_ID;
    progress_msg.data.progress.progress_percent = progress;
    progress_msg.data.progress.status = 1;

    udp_send(&progress_msg);
    printf("[Rover %d] Progress: %u%%\n", ROVER_ID, progress);
}

void send_complete(AssignMissionMsg *assign)
{
    Message complete_msg;
    complete_msg.type = MSG_MISSION_COMPLETE;
    complete_msg.data.complete.seq = 1;
    complete_msg.data.complete.mission_id = assign->mission_id;
    complete_msg.data.complete.rover_id = ROVER_ID;
    complete_msg.data.complete.result = 0;
    strcpy(complete_msg.data.complete.summary, "Missão completada com sucesso!");

    udp_send(&complete_msg);
    printf("[Rover %d] Missão %u completada!\n", ROVER_ID, assign->mission_id);
}

void execute_mission(AssignMissionMsg *assign)
{
    printf("[Rover %d] Executando missão %u...\n", ROVER_ID, assign->mission_id);

    uint8_t progress = 0;
    while (progress < 100)
    {
        sleep(1);
        progress += 20;
        if (progress > 100)
            progress = 100;
        send_progress(assign, progress);
    }

    send_complete(assign);
}

// ======================== Inicialização ========================
int init_rover(uint16_t port)
{
    sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (sock < 0)
    {
        perror("socket");
        return 0;
    }

    struct sockaddr_in rover_addr;
    rover_addr.sin_family = AF_INET;
    rover_addr.sin_port = htons(port);
    rover_addr.sin_addr.s_addr = INADDR_ANY;

    if (bind(sock, (struct sockaddr *)&rover_addr, sizeof(rover_addr)) < 0)
    {
        perror("bind");
        return 0;
    }

    nave_addr.sin_family = AF_INET;
    nave_addr.sin_port = htons(5000); // porta da Nave-Mãe
    inet_pton(AF_INET, "127.0.0.1", &nave_addr.sin_addr);

    return 1;
}

// ======================== Main ================================
int main(int argc, char *argv[])
{
    if (argc != 3)
    {
        printf("Uso: %s <ROVER_ID> <ROVER_PORT>\n", argv[0]);
        return 1;
    }

    ROVER_ID = atoi(argv[1]);
    ROVER_PORT = atoi(argv[2]);

    if (!init_rover(ROVER_PORT))
        return 1;

    send_request_mission();

    Message recv_msg;
    socklen_t addr_len = sizeof(nave_addr);

    while (1)
    {
        ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                             (struct sockaddr *)&nave_addr, &addr_len);
        if (n < 0)
        {
            perror("recvfrom");
            continue;
        }

        if (recv_msg.type == MSG_ASSIGN_MISSION)
        {
            send_ack(recv_msg.data.assign.mission_id);
            execute_mission(&recv_msg.data.assign);
        }
    }

    close(sock);
    return 0;
}
