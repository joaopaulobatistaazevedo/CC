#ifndef MOTHERSHIP_MISSION_MGMT_H
#define MOTHERSHIP_MISSION_MGMT_H

#include "mothership_rover_mgmt.h"
#include "mothership_protocol.h"

#define TOTAL_MISSIONS 5

// Contexto de gestão de missões
typedef struct {
    AssignMissionMsg missions[TOTAL_MISSIONS];
    int missions_assigned[TOTAL_MISSIONS];
} MissionManager;

// Funções de gestão de missões
MissionManager* mission_manager_create(void);
void mission_manager_destroy(MissionManager *mgr);

void mission_manager_init_default_missions(MissionManager *mgr);

int mission_manager_assign_mission_to_rover(MissionManager *mgr, 
                                            ProtocolContext *protocol,
                                            RoverInfo *rover);

#endif // MOTHERSHIP_MISSION_MGMT_H