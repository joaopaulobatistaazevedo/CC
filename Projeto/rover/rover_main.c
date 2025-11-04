#include "rover.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

int main(int argc, char *argv[])
{
    if (argc < 4)
    {
        printf("Uso: %s <ROVER_ID> <PORTA> <CAP1> [CAP2] ... [CAP%d]\n",
               argv[0], MAX_CAPS);
        printf("Capacidades: 0=CAMERA, 1=DRILL, 2=ANALYSIS, 3=WEATHER\n");
        printf("           ou CAMERA, DRILL, ANALYSIS, WEATHER\n");
        return 1;
    }

    uint8_t rover_id = atoi(argv[1]);
    uint16_t rover_port = atoi(argv[2]);
    int num_caps = argc - 3;

    if (num_caps > MAX_CAPS)
    {
        printf("Erro: máximo de %d capacidades permitidas\n", MAX_CAPS);
        return 1;
    }

    // Processar capacidades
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

        // Evitar duplicados
        int duplicate = 0;
        for (int j = 0; j < unique_count; j++)
        {
            if (c == caps[j])
            {
                duplicate = 1;
                break;
            }
        }

        if (!duplicate)
        {
            caps[unique_count++] = c;
        }
    }

    // Criar contexto do rover
    RoverContext *ctx = rover_create(rover_id, rover_port, caps, unique_count,
                                     "127.0.0.1", 5000);
    if (!ctx)
    {
        printf("Erro: Falha ao criar rover\n");
        return 1;
    }

    // Registar handlers de mensagens
    rover_register_handler(ctx, MSG_ASSIGN_MISSION, handle_assign_mission);
    // rover_register_handler(ctx, MSG_ACK, handle_ack);

    // Executar loop principal
    rover_run(ctx);

    // Cleanup
    rover_destroy(ctx);

    return 0;
}