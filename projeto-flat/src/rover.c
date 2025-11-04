#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <arpa/inet.h>
#include <sys/select.h>
#include <time.h>
#include "message_format.h"

#define MAX_CAPS 5
#define ACK_TIMEOUT 10
#define MAX_RETRIES 5

int sock;                     // Socket UDP usado pelo rover
struct sockaddr_in nave_addr; // Endereço da nave-mãe
uint8_t ROVER_ID;             // Identificador único do rover
uint16_t ROVER_PORT;          // Porta de comunicação do rover

// ======================== Estruturas ============================

// Estrutura que define as condições esperadas para o ACK
typedef struct
{
    uint8_t expected_ref_type; // Tipo de mensagem que esperamos no ACK
    uint32_t expected_ref_id;  // ID de referência da mensagem esperada
    int check_ref_id;          // Indica se o ID deve ser verificado (1) ou não (0)
} AckConfig;

// ======================== Funções Auxiliares ============================

// Converte o nome de uma capacidade (ex: "CAMERA") para o código interno correspondente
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
    return 0xFF; // Valor inválido
}

// Envia uma mensagem UDP para a nave-mãe
void udp_send(Message *msg)
{
    sendto(sock, msg, sizeof(Message), 0, (struct sockaddr *)&nave_addr, sizeof(nave_addr));
}

// ======================== Envio Confiável ============================

// Função genérica para envio confiável de mensagens (com retransmissão e espera de ACK)
int reliable_send(Message *msg, AckConfig *ack_config)
{
    int retries = 0;
    time_t last_send_time = 0;
    int ack_received = 0;

    // Envia a mensagem pela primeira vez
    udp_send(msg);
    last_send_time = time(NULL);
    retries++;

    printf("[Rover %d] Mensagem enviada (tipo %d), aguardando ACK...\n",
           ROVER_ID, msg->type);

    // Loop de espera e retransmissão até receber o ACK ou atingir o limite
    while (!ack_received && retries <= MAX_RETRIES)
    {
        fd_set readfds;
        struct timeval tv;

        FD_ZERO(&readfds);
        FD_SET(sock, &readfds);

        // Calcula o tempo restante até à próxima retransmissão
        time_t now = time(NULL);
        int elapsed = difftime(now, last_send_time);
        int remaining = ACK_TIMEOUT - elapsed;

        if (remaining <= 0)
        {
            // Se o tempo de espera expirou, reenviar a mensagem
            if (retries < MAX_RETRIES)
            {
                udp_send(msg);
                retries++;
                last_send_time = time(NULL);
                printf("[Rover %d] Reenvio da mensagem (%d/%d)\n",
                       ROVER_ID, retries, MAX_RETRIES);
                continue;
            }
            else
            {
                // Se já foram feitas demasiadas tentativas, abortar
                printf("[Rover %d] Falha: ACK não recebido após %d tentativas\n",
                       ROVER_ID, MAX_RETRIES);
                return 0;
            }
        }

        // Configura o timeout para o select()
        tv.tv_sec = remaining;
        tv.tv_usec = 0;

        // Espera por atividade no socket (receção de mensagens)
        int ready = select(sock + 1, &readfds, NULL, NULL, &tv);

        if (ready > 0)
        {
            Message recv_msg;
            struct sockaddr_in sender_addr;
            socklen_t sender_len = sizeof(sender_addr);

            // Recebe mensagem vinda de qualquer origem
            ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                                 (struct sockaddr *)&sender_addr, &sender_len);

            // Ignora mensagens com tamanho incorreto
            if (n != sizeof(Message))
                continue;

            // Garante que a mensagem veio da nave-mãe
            if (sender_addr.sin_addr.s_addr != nave_addr.sin_addr.s_addr ||
                sender_addr.sin_port != nave_addr.sin_port)
            {
                printf("[Rover %d] Ignorando mensagem de endereço desconhecido\n", ROVER_ID);
                continue;
            }

            // Verifica se é um ACK
            if (recv_msg.type == MSG_ACK)
            {
                // Verifica se o tipo e (opcionalmente) o ID correspondem ao esperado
                int is_our_ack = (recv_msg.data.ack.ref_type == ack_config->expected_ref_type);

                if (ack_config->check_ref_id)
                {
                    is_our_ack = is_our_ack &&
                                 (recv_msg.data.ack.ref_id == ack_config->expected_ref_id);
                }

                // Se for o ACK esperado, marca como recebido
                if (is_our_ack)
                {
                    ack_received = 1;
                    printf("[Rover %d] ACK recebido com sucesso!\n", ROVER_ID);
                }
            }
        }
    }

    return ack_received;
}

// ======================== Funções de Envio ============================

// Envia pedido de missão à nave, com retransmissão automática
int send_request_mission(uint8_t *caps, int cap_count)
{
    Message msg = {0};
    msg.type = MSG_REQUEST_MISSION;
    msg.data.request.rover_id = ROVER_ID;
    msg.data.request.status = STATUS_READY;
    msg.data.request.capability_count = cap_count;
    memcpy(msg.data.request.capabilities, caps, cap_count);

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_REQUEST_MISSION,
        .check_ref_id = 0};

    return reliable_send(&msg, &ack_cfg);
}

// Envia ACK para confirmar receção de uma missão atribuída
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

// Envia progresso de missão e espera pelo ACK correspondente
int send_progress(uint32_t mission_id, uint8_t percent)
{
    Message msg = {0};
    msg.type = MSG_MISSION_PROGRESS;
    msg.data.progress.rover_id = ROVER_ID;
    msg.data.progress.mission_id = mission_id;
    msg.data.progress.progress_percent = percent;
    msg.data.progress.status = STATUS_BUSY;

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_MISSION_PROGRESS,
        .expected_ref_id = mission_id,
        .check_ref_id = 1};

    return reliable_send(&msg, &ack_cfg);
}

// Envia mensagem de conclusão de missão
int send_complete(uint32_t mission_id)
{
    Message msg = {0};
    msg.type = MSG_MISSION_COMPLETE;
    msg.data.complete.rover_id = ROVER_ID;
    msg.data.complete.mission_id = mission_id;
    msg.data.complete.result = 0;
    strcpy(msg.data.complete.summary, "Missão concluída com sucesso!");

    AckConfig ack_cfg = {
        .expected_ref_type = MSG_MISSION_COMPLETE,
        .expected_ref_id = mission_id,
        .check_ref_id = 1};

    return reliable_send(&msg, &ack_cfg);
}

// ======================== Execução de Missão ============================

// Simula a execução de uma missão, enviando atualizações de progresso e conclusão
void execute_mission(AssignMissionMsg *assign)
{
    printf("[Rover %d] A executar missão %u (duração: %us, update: %us)...\n",
           ROVER_ID, assign->mission_id, assign->duration_seconds, assign->update_interval_seconds);

    // Calcula quantas atualizações de progresso serão enviadas
    int total_updates = assign->duration_seconds / assign->update_interval_seconds;
    if (total_updates == 0)
        total_updates = 1;

    // Loop de execução com envio periódico do progresso
    for (int i = 0; i <= total_updates; i++)
    {
        uint8_t percent = (i * 100) / total_updates;

        if (!send_progress(assign->mission_id, percent))
        {
            printf("[Rover %d] ERRO: Falha ao enviar progresso da missão %u\n",
                   ROVER_ID, assign->mission_id);
            return;
        }

        if (i < total_updates)
        {
            sleep(assign->update_interval_seconds);
        }
    }

    // Envia mensagem de missão concluída
    if (!send_complete(assign->mission_id))
    {
        printf("[Rover %d] ERRO: Falha ao enviar conclusão da missão %u\n",
               ROVER_ID, assign->mission_id);
        return;
    }

    printf("[Rover %d] Missão %u concluída com sucesso!\n", ROVER_ID, assign->mission_id);
}

// ======================== Inicialização ============================

// Cria e configura o socket UDP do rover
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

    // Associa o socket à porta local do rover
    if (bind(sock, (struct sockaddr *)&rover_addr, sizeof(rover_addr)) < 0)
    {
        perror("bind");
        return 0;
    }

    // Define o endereço da nave-mãe
    nave_addr.sin_family = AF_INET;
    nave_addr.sin_port = htons(5000);
    inet_pton(AF_INET, "127.0.0.1", &nave_addr.sin_addr);

    return 1;
}

// ======================== Main ================================

int main(int argc, char *argv[])
{
    // Valida argumentos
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

    // Verifica número máximo de capacidades
    if (num_caps > MAX_CAPS)
    {
        printf("Erro: máximo de %d capacidades permitidas\n", MAX_CAPS);
        return 1;
    }

    // Armazena as capacidades indicadas na linha de comando
    uint8_t caps[MAX_CAPS];
    memset(caps, 0xFF, sizeof(caps));

    int unique_count = 0;
    for (int i = 0; i < num_caps; i++)
    {
        uint8_t c = parse_capability(argv[i + 3]);
        if (c == 0xFF)
        {
            printf("Erro: capacidade inválida (%s)\n", argv[i + 3]);
            return 1;
        }

        // Evita capacidades duplicadas
        int duplicate = 0;
        for (int j = 0; j < unique_count; j++)
            if (c == caps[j])
                duplicate = 1;

        if (!duplicate)
            caps[unique_count++] = c;
    }

    num_caps = unique_count;

    // Inicializa socket e ligação com a nave
    if (!init_rover(ROVER_PORT))
        return 1;

    printf("[Rover %d] Capacidades registadas: ", ROVER_ID);
    for (int i = 0; i < num_caps; i++)
        printf("%d ", caps[i]);
    printf("\n");

    // Envia primeiro pedido de missão
    if (!send_request_mission(caps, num_caps))
    {
        printf("[Rover %d] ERRO: Não foi possível registar com a nave\n", ROVER_ID);
        return 1;
    }

    printf("[Rover %d] Registo bem-sucedido! A aguardar missão...\n", ROVER_ID);

    // Loop principal: fica à escuta de missões atribuídas
    while (1)
    {
        Message recv_msg;
        struct sockaddr_in sender_addr;
        socklen_t sender_len = sizeof(sender_addr);

        // Recebe mensagens UDP
        ssize_t n = recvfrom(sock, &recv_msg, sizeof(Message), 0,
                             (struct sockaddr *)&sender_addr, &sender_len);

        if (n <= 0)
            continue;

        // Verifica tamanho e origem
        if (n != sizeof(Message))
        {
            printf("[Rover %d] Mensagem inválida (tamanho %zd)\n", ROVER_ID, n);
            continue;
        }

        if (sender_addr.sin_addr.s_addr != nave_addr.sin_addr.s_addr ||
            sender_addr.sin_port != nave_addr.sin_port)
        {
            printf("[Rover %d] Ignorando mensagem de endereço desconhecido\n", ROVER_ID);
            continue;
        }

        // Caso receba uma nova missão
        if (recv_msg.type == MSG_ASSIGN_MISSION)
        {
            printf("[Rover %d] Missão %u atribuída!\n",
                   ROVER_ID, recv_msg.data.assign.mission_id);

            // Confirma receção da missão
            send_ack(recv_msg.data.assign.mission_id);

            // Executa a missão e envia progresso
            execute_mission(&recv_msg.data.assign);

            // Pede nova missão após concluir
            printf("[Rover %d] A aguardar nova missão...\n", ROVER_ID);
            if (!send_request_mission(caps, num_caps))
            {
                printf("[Rover %d] AVISO: Falha ao pedir nova missão\n", ROVER_ID);
            }
        }
    }

    close(sock);
    return 0;
}
