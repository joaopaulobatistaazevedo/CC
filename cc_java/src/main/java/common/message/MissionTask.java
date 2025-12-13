package common.message;

/**
 * Enum de tipos de missão dos protocolos.
 */
public enum MissionTask {
    TASK_CAPTURE_IMAGES(1),
    TASK_MAP_ZONE(2),
    TASK_COLLECT_SAMPLE(3),
    TASK_WEATHER_ANALYSIS(4);

    private final int code;

    MissionTask(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static MissionTask fromCode(int code) {
        for (MissionTask task : values()) {
            if (task.code == code) {
                return task;
            }
        }
        throw new IllegalArgumentException("Código de MissionTask inválido: " + code);
    }
}
