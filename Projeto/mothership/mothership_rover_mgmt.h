#ifndef MOTHERSHIP_ROVER_MGMT_H
#define MOTHERSHIP_ROVER_MGMT_H

#include "message_format.h"
#include <netinet/in.h>

#define MAX_ROVERS 10

// Informação sobre cada rover registado
typedef struct RoverInfo RoverInfo;

// Contexto de gestão de rovers
typedef struct RoverManager RoverManager;

// Funções de gestão
RoverManager *rover_manager_create(void);
void rover_manager_destroy(RoverManager *mgr);

// Define que o rover está à espera de nova missão
void rover_manager_set_waiting(RoverManager *mgr, uint8_t rover_id, int waiting);

// Atualiza o endereço do rover
void rover_manager_set_address(RoverManager *mgr, uint8_t rover_id, struct sockaddr_in addr);

uint8_t rover_get_id(RoverInfo *rover);
struct sockaddr_in rover_get_address(RoverInfo *rover);
bool rover_is_waiting(RoverInfo *rover);
void rover_set_waiting(RoverInfo *rover, bool waiting);

RoverInfo *rover_manager_find_rover(RoverManager *mgr, uint8_t rover_id);

void rover_manager_register_rover(RoverManager *mgr, uint8_t rover_id,
                                  uint8_t *caps, uint8_t cap_count,
                                  struct sockaddr_in addr);

int rover_manager_has_capability(RoverInfo *r, uint8_t cap);

int rover_manager_meets_requirements(RoverInfo *r, MissionTask task);

#endif // MOTHERSHIP_ROVER_MGMT_H