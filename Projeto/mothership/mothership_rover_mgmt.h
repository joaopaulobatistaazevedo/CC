#ifndef MOTHERSHIP_ROVER_MGMT_H
#define MOTHERSHIP_ROVER_MGMT_H

#include "message_format.h"
#include <netinet/in.h>

#define MAX_ROVERS 10

// Informação sobre cada rover registado
typedef struct
{
    uint8_t id;
    uint8_t capabilities[MAX_ROVER_CAPS];
    uint8_t capability_count;
    struct sockaddr_in addr;
    int waiting;
    int registered;
} RoverInfo;

// Contexto de gestão de rovers
typedef struct
{
    RoverInfo rovers[MAX_ROVERS];
    int rover_count;
} RoverManager;

// Funções de gestão
RoverManager *rover_manager_create(void);
void rover_manager_destroy(RoverManager *mgr);

RoverInfo *rover_manager_find_rover(RoverManager *mgr, uint8_t rover_id);

void rover_manager_register_rover(RoverManager *mgr, uint8_t rover_id,
                                  uint8_t *caps, uint8_t cap_count,
                                  struct sockaddr_in addr);

int rover_manager_has_capability(RoverInfo *r, uint8_t cap);

int rover_manager_meets_requirements(RoverInfo *r, MissionTask task);

#endif // MOTHERSHIP_ROVER_MGMT_H