#ifndef MESSAGE_FORMAT_H
#define MESSAGE_FORMAT_H

#include <stdint.h>
#include <stdbool.h>
#include <string.h>

#define MAX_PAYLOAD 256
#define MAX_ROVER_CAPS 8

// ===== Tipos de mensagens =====
typedef enum
{
    MSG_REQUEST_MISSION = 0,
    MSG_ASSIGN_MISSION = 1,
    MSG_MISSION_PROGRESS = 2,
    MSG_MISSION_COMPLETE = 3,
    MSG_ACK = 4,
    MSG_TELEMETRY = 5
} MessageType;

// ===== Status do rover =====
typedef enum
{
    STATUS_READY = 0,
    STATUS_BUSY = 1,
    STATUS_RECHARGING = 2
} RoverStatus;

// ===== Capacidades dos rovers =====
typedef enum
{
    CAP_CAMERA = 0,
    CAP_DRILL = 1,
    CAP_ANALYSIS_UNIT = 2,
    CAP_WEATHER_SENSOR = 3
} RoverCapability;

// ===== Tipos de missão =====
typedef enum
{
    TASK_CAPTURE_IMAGES = 0,
    TASK_MAP_ZONE = 1,
    TASK_COLLECT_SAMPLE = 2,
    TASK_WEATHER_ANALYSIS = 3
} MissionTask;

// Coordenadas 2D
typedef struct
{
    float x;
    float y;
} Coord2D;

// Área retangular
typedef struct AreaRect
{
    Coord2D p1;
    Coord2D p2;
} AreaRect;

// ===== Mensagens específicas =====

// REQUEST_MISSION
typedef struct RequestMissionMsg
{
    uint8_t rover_id;
    uint8_t status;                       // RoverStatus
    uint8_t capability_count;             // nº de capacidades válidas
    uint8_t capabilities[MAX_ROVER_CAPS]; // codigos de capacidade
} RequestMissionMsg;

typedef struct CaptureParams
{
    uint8_t photo_count;
    uint16_t resolution; // ex: 1080 = 1080p
} CaptureParams;

typedef struct SampleParams
{
    uint8_t sample_count;
    float depth_cm;
} SampleParams;

// ASSIGN_MISSION
typedef struct AssignMissionMsg
{
    uint8_t task; // MissionTask
    // uint32_t mission_id;

    uint16_t duration_seconds;
    uint16_t update_interval_seconds;

    uint8_t param_count; // nº de parâmetros específicos válidos

    union
    {
        AreaRect area;  // usado em MAP_ZONE
        Coord2D target; // usado em CAPTURE ou SAMPLE
    } location;
    union
    {
        CaptureParams capture;
        SampleParams sample;
    } params;

    uint8_t priority; // 0=LOW,1=MEDIUM,2=HIGH (opcional)
} AssignMissionMsg;

// ACK
typedef struct
{
    // uint32_t seq;
    uint32_t ref_id;  // mission_id ou seq relacionado
    uint8_t ref_type; // MessageType
    uint8_t rover_id;
} AckMsg;

// MISSION_PROGRESS
typedef struct
{
    // uint32_t seq;
    // uint32_t mission_id;
    uint8_t rover_id;
    uint8_t progress_percent; // 0-100
    uint8_t status;           // estado da missão
} ProgressMsg;

// MISSION_COMPLETE
typedef struct
{
    // uint32_t seq;
    // uint32_t mission_id;
    uint8_t rover_id;
    uint8_t result; // 0=SUCCESS,1=FAIL
    char summary[MAX_PAYLOAD];
} MissionCompleteMsg;

// TELEMETRY
typedef struct
{
    Coord2D position;
    // float temperature;
    // float radiation;
    // float humidity;
    // float wind_speed;
    uint8_t status; // RoverStatus
    float battery;  // %
    float speed;
    bool moving;
} TelemetryMsg;

// ===== Mensagem unificada =====
typedef struct
{
    uint8_t type;        // MessageType
    uint8_t rover_id;    // ID do rover
    uint32_t mission_id; // ID da missão
    union
    {
        RequestMissionMsg request;
        AssignMissionMsg assign;
        ProgressMsg progress;
        MissionCompleteMsg complete;
        AckMsg ack;
        TelemetryMsg telemetry;
    } payload;
} Message;

// ===== Requisitos de missão =====
typedef struct
{
    MissionTask task;
    uint8_t required_caps[MAX_ROVER_CAPS];
    uint8_t required_count;
} MissionRequirements;

// ===== Requisitos base das missões =====
static const MissionRequirements mission_requirements[] = {
    {TASK_CAPTURE_IMAGES, {CAP_CAMERA}, 1},
    {TASK_MAP_ZONE, {CAP_CAMERA}, 1},
    {TASK_COLLECT_SAMPLE, {CAP_DRILL, CAP_ANALYSIS_UNIT}, 2},
    {TASK_WEATHER_ANALYSIS, {CAP_WEATHER_SENSOR}, 1}};

#endif
