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
typedef struct
{
    Coord2D p1;
    Coord2D p2;
} AreaRect;

// ===== Mensagens específicas =====

// REQUEST_MISSION
typedef struct
{
    // uint32_t seq;                           // número de sequência
    uint8_t rover_id;
    uint8_t status;                       // RoverStatus
    uint8_t capability_count;             // nº de capacidades válidas
    uint8_t capabilities[MAX_ROVER_CAPS]; // codigos de capacidade
} RequestMissionMsg;

typedef struct
{
    uint8_t photo_count;
    uint16_t resolution; // ex: 1080 = 1080p
} CaptureParams;

typedef struct
{
    uint8_t sample_count;
    float depth_cm;
} SampleParams;

// ASSIGN_MISSION
typedef struct
{
    // Campos de 4 bytes primeiro (alinhamento natural)
    uint32_t mission_id;

    // Campos de 2 bytes
    uint16_t duration_seconds;
    uint16_t update_interval_seconds;

    // Campos de 1 byte juntos
    uint8_t task; // MissionTask
    uint8_t param_count;
    uint8_t priority; // 0=LOW,1=MEDIUM,2=HIGH
    uint8_t _padding; // Explícito para alinhar union

    // Unions no final (já estão alinhados)
    union
    {
        AreaRect area;  // MAP_ZONE
        Coord2D target; // CAPTURE ou SAMPLE
    } location;

    union
    {
        CaptureParams capture;
        SampleParams sample;
    } params;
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
    uint32_t mission_id;
    uint8_t rover_id;
    uint8_t progress_percent; // 0-100
    uint8_t status;           // estado da missão
} ProgressMsg;

// MISSION_COMPLETE
typedef struct
{
    // uint32_t seq;
    uint32_t mission_id;
    uint8_t rover_id;
    uint8_t result; // 0=SUCCESS,1=FAIL
    char summary[MAX_PAYLOAD];
} MissionCompleteMsg;

// TELEMETRY
typedef struct
{
    uint8_t rover_id;
    uint32_t mission_id;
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
    uint8_t type; // MessageType
    union
    {
        RequestMissionMsg request;
        AssignMissionMsg assign;
        ProgressMsg progress;
        MissionCompleteMsg complete;
        AckMsg ack;
        TelemetryMsg telemetry;
    } data;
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

// ===== Funções auxiliares =====

// Verifica se um RoverStatus é válido
static inline bool is_valid_status(uint8_t status)
{
    return status <= STATUS_RECHARGING;
}

// Verifica se um MissionTask é válido
static inline bool is_valid_task(uint8_t task)
{
    return task <= TASK_WEATHER_ANALYSIS;
}

// Verifica se um RoverCapability é válido
static inline bool is_valid_capability(uint8_t cap)
{
    return cap <= CAP_WEATHER_SENSOR;
}

// Copia string com segurança
static inline void safe_copy_summary(char *dest, const char *src)
{
    strncpy(dest, src, MAX_PAYLOAD - 1);
    dest[MAX_PAYLOAD - 1] = '\0';
}

#endif
