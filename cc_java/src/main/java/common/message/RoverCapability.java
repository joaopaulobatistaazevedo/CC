package common.message;

/**
 * Enum de capacidades dos rovers.
 */
public enum RoverCapability {
    CAP_CAMERA(1),
    CAP_DRILL(2),
    CAP_ANALYSIS_UNIT(3),
    CAP_WEATHER_SENSOR(4);

    private final int code;

    RoverCapability(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static RoverCapability fromCode(int code) {
        for (RoverCapability cap : values()) {
            if (cap.code == code) {
                return cap;
            }
        }
        throw new IllegalArgumentException("Código de RoverCapability inválido: " + code);
    }
}
