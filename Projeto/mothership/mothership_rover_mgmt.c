#include "mothership_rover_mgmt.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

struct RoverInfo
{
    uint8_t id;
    uint8_t capabilities[MAX_ROVER_CAPS];
    uint8_t capability_count;
    struct sockaddr_in addr;
    int waiting;
    int registered;
};

// Contexto de gestão de rovers
struct RoverManager
{
    RoverInfo rovers[MAX_ROVERS];
    int rover_count;
};

uint8_t rover_get_id(RoverInfo *r)
{
    return r->id;
}

struct sockaddr_in rover_get_address(RoverInfo *r)
{
    return r->addr;
}

int rover_is_waiting(RoverInfo *r)
{
    return r->waiting;
}

void rover_manager_set_waiting(RoverManager *mgr, uint8_t rover_id, int waiting)
{
    RoverInfo *r = rover_manager_find_rover(mgr, rover_id);
    if (r)
    {
        r->waiting = waiting;
    }
}

void rover_set_waiting(RoverInfo *rover, int waiting)
{
    if (rover)
    {
        rover->waiting = waiting;
    }
}

void rover_manager_set_address(RoverManager *mgr, uint8_t rover_id, struct sockaddr_in addr)
{
    RoverInfo *r = rover_manager_find_rover(mgr, rover_id);
    if (r)
    {
        r->addr = addr;
    }
}

RoverManager *rover_manager_create(void)
{
    RoverManager *mgr = (RoverManager *)malloc(sizeof(RoverManager));
    if (!mgr)
        return NULL;

    memset(mgr->rovers, 0, sizeof(mgr->rovers));
    mgr->rover_count = 0;

    return mgr;
}

void rover_manager_destroy(RoverManager *mgr)
{
    free(mgr);
}

RoverInfo *rover_manager_find_rover(RoverManager *mgr, uint8_t rover_id)
{
    for (int i = 0; i < mgr->rover_count; i++)
    {
        if (mgr->rovers[i].id == rover_id && mgr->rovers[i].registered)
        {
            return &mgr->rovers[i];
        }
    }
    return NULL;
}

void rover_manager_register_rover(RoverManager *mgr, uint8_t rover_id,
                                  uint8_t *caps, uint8_t cap_count,
                                  struct sockaddr_in addr)
{
    if (mgr->rover_count >= MAX_ROVERS)
    {
        printf("[Nave-Mãe] Limite de rovers atingido\n");
        return;
    }

    RoverInfo *r = &mgr->rovers[mgr->rover_count++];
    r->id = rover_id;
    memcpy(r->capabilities, caps, cap_count);
    r->capability_count = cap_count;
    r->addr = addr;
    r->registered = 1;
    r->waiting = 1;

    printf("[Nave-Mãe] Rover %u registado com %d capacidades\n", rover_id, cap_count);
}

int rover_manager_has_capability(RoverInfo *r, uint8_t cap)
{
    for (int i = 0; i < r->capability_count; i++)
    {
        if (r->capabilities[i] == cap)
        {
            return 1;
        }
    }
    return 0;
}

int rover_manager_meets_requirements(RoverInfo *r, MissionTask task)
{
    for (int i = 0; i < (int)(sizeof(mission_requirements) / sizeof(MissionRequirements)); i++)
    {
        if (mission_requirements[i].task == task)
        {
            for (int j = 0; j < mission_requirements[i].required_count; j++)
            {
                if (!rover_manager_has_capability(r, mission_requirements[i].required_caps[j]))
                {
                    return 0;
                }
            }
            return 1;
        }
    }
    return 0;
}