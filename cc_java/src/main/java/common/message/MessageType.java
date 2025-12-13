package common.message;

/**
 * Enum de tipos de mensagem dos protocolos.
 */
public enum MessageType {
    MSG_REQUEST_MISSION(1),
    MSG_ASSIGN_MISSION(2),
    MSG_MISSION_PROGRESS(3),
    MSG_MISSION_COMPLETE(4),
    MSG_ACK(5),
    MSG_TELEMETRY(6),
    MSG_HEARTBEAT(7);

    private final int code;

    MessageType(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static MessageType fromCode(int code) {
        for (MessageType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Código de MessageType inválido: " + code);
    }
}
