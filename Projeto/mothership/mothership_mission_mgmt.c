#include "mothership_mission_mgmt.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

MissionManager* mission_manager_create(void)
{
    MissionManager *mgr = (MissionManager*)malloc(sizeof(MissionManager));
    if (!mgr) return NULL;
    
    memset(mgr, 0, sizeof(MissionManager));
    
    return mgr;
}

void mission_manager_destroy(MissionManager *mgr)
{
    free(mgr);
}

void mission_manager_init_default_missions(MissionManager *mgr)
{
    mgr->missions[0] = (AssignMissionMsg){
        .task = TASK_CAPTURE_IMAGES, 
        .mission_id = 1, 
        .duration_seconds = 30, 
        .update_interval_seconds = 10, 
        .location.target = {50, 30}, 
        .param_count = 2, 
        .params.capture = {.photo_count = 5, .resolution = 1080}, 
        .priority = 1
    };
    
    mgr->missions[1] = (AssignMissionMsg){
        .task = TASK_MAP_ZONE, 
        .mission_id = 2, 
        .duration_seconds = 40, 
        .update_interval_seconds = 10, 
        .location.area = {{100, 50}, {120, 70}}, 
        .param_count = 0, 
        .priority = 2
    };
    
    mgr->missions[2] = (AssignMissionMsg){
        .task = TASK_COLLECT_SAMPLE, 
        .mission_id = 3, 
        .duration_seconds = 20, 
        .update_interval_seconds = 10, 
        .location.target = {75, 25}, 
        .param_count = 2, 
        .params.sample = {.sample_count = 3, .depth_cm = 10.0}, 
        .priority = 3
    };
    
    mgr->missions[3] = (AssignMissionMsg){
        .task = TASK_MAP_ZONE, 
        .mission_id = 4, 
        .duration_seconds = 30, 
        .update_interval_seconds = 5, 
        .location.area = {{130, 60}, {160, 90}}, 
        .param_count = 0, 
        .priority = 0
    };
    
    mgr->missions[4] = (AssignMissionMsg){
        .task = TASK_CAPTURE_IMAGES, 
        .mission_id = 5, 
        .duration_seconds = 10, 
        .update_interval_seconds = 3, 
        .location.target = {95, 45}, 
        .param_count = 2, 
        .params.capture = {.photo_count = 3, .resolution = 720}, 
        .priority = 1
    };
}

int mission_manager_assign_mission_to_rover(MissionManager *mgr, 
                                            ProtocolContext *protocol,
                                            RoverInfo *rover)
{
    if (!rover->waiting) {
        return 0;
    }

    for (int i = 0; i < TOTAL_MISSIONS; i++) {
        if (mgr->missions_assigned[i]) {
            continue;
        }

        AssignMissionMsg *m = &mgr->missions[i];
        if (!rover_manager_meets_requirements(rover, m->task)) {
            continue;
        }

        Message msg = {0};
        msg.type = MSG_ASSIGN_MISSION;
        msg.data.assign = *m;

        AckConfig ack_cfg = {
            .expected_ref_type = MSG_ASSIGN_MISSION,
            .expected_ref_id = m->mission_id,
            .check_ref_id = 1
        };

        if (protocol_reliable_send(protocol, &msg, &rover->addr, &ack_cfg)) {
            printf("[Nave-Mãe] Missão %u atribuída ao Rover %u (task %u, prioridade %u)\n",
                   m->mission_id, rover->id, m->task, m->priority);
            mgr->missions_assigned[i] = 1;
            rover->waiting = 0;
            return 1;
        } else {
            printf("[Nave-Mãe] ERRO: Falha ao atribuir missão %u ao Rover %u\n",
                   m->mission_id, rover->id);
            return 0;
        }
    }

    printf("[Nave-Mãe] Nenhuma missão compatível disponível para Rover %u\n", rover->id);
    return 0;
}