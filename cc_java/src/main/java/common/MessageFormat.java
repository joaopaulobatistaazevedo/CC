package common;

import common.payloads.Payload;

public class MessageFormat{
    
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
            for (MessageType cap : values()) {
                if (cap.code == code)
                    return cap;
            }
            throw new IllegalArgumentException("Código inválido: " + code);
        }
    }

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
            for (RoverStatus cap : values()) {
                if (cap.code == code)
                    return cap;
            }
            throw new IllegalArgumentException("Código inválido: " + code);
        }
    }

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
                if (cap.code == code)
                    return cap;
            }
            throw new IllegalArgumentException("Código inválido: " + code);
        }
    }

    public enum MissionTask {

        TASK_CAPTURE_IMAGES(1),
        TASK_MAP_ZONE(2),
        TASK_COLLECT_SAMPLE(3);
        // TASK_WEATHER_ANALYSIS(4);

        private final int code;

        MissionTask(int code) {
            this.code = code;
        }

        public int getCode() {
            return code;
        }

        public static MissionTask fromCode(int code) {
            for (MissionTask cap : values()) {
                if (cap.code == code)
                    return cap;
            }
            throw new IllegalArgumentException("Código inválido: " + code);
        }
    }

    public static class Message<T extends Payload> implements Payload{
        public MessageType type;
        public int roverId;
        public int seq;
        public T payload;

        public Message() {
        }

        public Message(MessageType type, int roverId, int seq, T payload) {
            this.type = type;
            this.roverId = roverId;
            this.seq = seq;
            this.payload = payload;
        }

        @Override
        public byte[] serialize() {
            byte[] data = new byte[12 + payload.serialize().length];
            
            writeInt(type.getCode(), data, 0);
            writeInt(roverId, data, 4);
            writeInt(seq, data, 8);
            byte[] payloadBytes = payload.serialize();

            System.arraycopy(payloadBytes, 0, data, 12, payloadBytes.length);
            
            return data;
        }

        // "fita cola" para nao ter de duplicar os metodos de leitura e escrita de payload
        // nem por numa classe a parte
        public void deserialize(byte[] data){}

        public void deserialize(byte[] data, T payloadInstance) {
            System.out.println("[Message] Desserializando mensagem..." + payloadInstance.getClass().getSimpleName());
            int p = 0;

            // 1) type (int de 4 bytes)
            int typeOrdinal = readInt(data, p);
            p += 4;
            this.type = MessageType.fromCode(typeOrdinal);

            // 2) roverId (int)
            this.roverId = readInt(data, p);
            p += 4;

            // 3) seq (int)
            this.seq = readInt(data, p);
            p += 4;

            // 4) payload = resto dos bytes
            int payloadLen = data.length - p;
            if (payloadLen < 0) {
                throw new IllegalArgumentException("Mensagem truncada, payloadLen < 0");
            }

            byte[] payloadBytes = new byte[payloadLen];
            System.arraycopy(data, p, payloadBytes, 0, payloadLen);

            this.payload = payloadInstance;
            this.payload.deserialize(payloadBytes);
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();

            sb.append("Message{");
            sb.append("type=").append(type);
            sb.append(", roverId=").append(roverId);
            sb.append(", seq=").append(seq);
            sb.append(", payload=");

            if (payload != null) {
                // se o payload tiver toString(), usa; senão só o nome da classe
                String payloadStr = payload.toString();
                if (payloadStr == null || payloadStr.startsWith(Object.class.getName())) {
                    sb.append(payload.getClass().getSimpleName());
                } else {
                    sb.append(payloadStr);
                }
            } else {
                sb.append("null");
            }

            sb.append("}");
            return sb.toString();
        }
    }
}