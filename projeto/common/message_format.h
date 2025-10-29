#ifndef MESSAGE_FORMAT_H
#define MESSAGE_FORMAT_H

#include <stdint.h>
#include <stdbool.h>

#define MAX_PAYLOAD 256
#define MAX_ROVER_CAPS 8

// Tipos de mensagens
typedef enum {
    MSG_REQUEST_MISSION = 0,
    MSG_ASSIGN_MISSION  = 1,
    MSG_MISSION_PROGRESS= 2,
    MSG_MISSION_COMPLETE= 3,
    MSG_ACK             = 4,
    MSG_TELEMETRY       = 5
} MessageType;

// Tipo de missão (1 byte)
typedef enum {
    TASK_CAPTURE_IMAGES = 0,
    TASK_MAP_ZONE      = 1,
    TASK_COLLECT_SAMPLE= 2,
    TASK_MAINTENANCE   = 3,
    TASK_INSTALL_DEVICE= 4
} MissionTask;

// Status do rover
typedef enum {
    STATUS_READY      = 0,
    STATUS_BUSY       = 1,
    STATUS_RECHARGING = 2
} RoverStatus;

// Coordenadas 2D
typedef struct {
    float x;
    float y;
} Coord2D;

// Área retangular
typedef struct {
    Coord2D p1;
    Coord2D p2;
} AreaRect;

// ===== Mensagens específicas =====

// REQUEST_MISSION
typedef struct {
    uint32_t seq;
    uint8_t rover_id;
    uint8_t status;              // RoverStatus
    uint8_t capabilities[MAX_ROVER_CAPS]; // codigos de capacidade
} RequestMissionMsg;

// ASSIGN_MISSION
typedef struct {
    uint8_t task;               // MissionTask
    uint32_t mission_id;
    AreaRect area;
    Coord2D target;             // opcional
    uint16_t duration_seconds;
    uint16_t update_interval_seconds;
    uint8_t priority;           // 0=LOW,1=MEDIUM,2=HIGH
    uint8_t params[MAX_PAYLOAD]; // parâmetros específicos
} AssignMissionMsg;

// ACK
typedef struct {
    uint32_t seq;
    uint32_t ref_id;            // mission_id ou seq relacionado
    uint8_t ref_type;           // MessageType
    uint8_t rover_id;
} AckMsg;

// MISSION_PROGRESS
typedef struct {
    uint32_t seq;
    uint32_t mission_id;
    uint8_t rover_id;
    uint8_t progress_percent;   // 0-100
    uint8_t status;             // estado da missão
} ProgressMsg;

// MISSION_COMPLETE
typedef struct {
    uint32_t seq;
    uint32_t mission_id;
    uint8_t rover_id;
    uint8_t result;             // 0=SUCCESS,1=FAIL
    char summary[MAX_PAYLOAD];
} MissionCompleteMsg;

// TELEMETRY
typedef struct {
    uint8_t rover_id;
    uint32_t mission_id;
    Coord2D position;
    float temperature;
    float radiation;
    float humidity;
    float wind_speed;
    uint8_t status;             // RoverStatus
    float battery;              // %
    float speed;
    bool moving;
} TelemetryMsg;

// ===== Mensagem unificada =====
typedef struct {
    uint8_t type;               // MessageType
    union {
        RequestMissionMsg request;
        AssignMissionMsg assign;
        ProgressMsg progress;
        MissionCompleteMsg complete;
        AckMsg ack;
        TelemetryMsg telemetry;
    } data;
} Message;

#endif
