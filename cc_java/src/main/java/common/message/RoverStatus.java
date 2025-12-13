package common.message;

/**
 * Enum de estados dos rovers.
 */
public enum RoverStatus {
    STATUS_READY(1),
    STATUS_BUSY(2),
    STATUS_RECHARGING(3),
    STATUS_TRAVELING(4),
    STATUS_SLEEP(5);

    private final int code;

    RoverStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static RoverStatus fromCode(int code) {
        for (RoverStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Código de RoverStatus inválido: " + code);
    }
}
