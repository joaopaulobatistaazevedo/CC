package common;

import java.nio.ByteBuffer;

import common.payloads.Payload;

/**
 * Formato genérico das mensagens entre Rover e Nave-Mãe.
 */
public class MessageFormat {

    // =============================ENUMS================================
    public enum MessageType {
        MSG_REQUEST_MISSION,
        MSG_ASSIGN_MISSION,
        MSG_MISSION_PROGRESS,
        MSG_MISSION_COMPLETE,
        MSG_ACK,
        MSG_TELEMETRY
    }

    public enum RoverStatus {
        STATUS_READY,
        STATUS_BUSY,
        STATUS_RECHARGING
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
            throw new IllegalArgumentException("Código de capability inválido: " + code);
        }
    }

    public enum MissionTask {
        TASK_CAPTURE_IMAGES,
        TASK_MAP_ZONE,
        TASK_COLLECT_SAMPLE,
        TASK_WEATHER_ANALYSIS
    }

    // ==============================MENSAGEM===============================
    public static class Message<T extends Payload> {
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

        /** Serializa a mensagem inteira (header + payload) */
        public byte[] serialize() {
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            
            // Header
            buffer.put((byte) type.ordinal());  // 1 byte
            buffer.putInt(roverId);             // 4 bytes
            buffer.putInt(seq);                 // 4 bytes
            
            // Payload
            int posBeforePayload = buffer.position();
            payload.serialize(buffer);
            int payloadSize = buffer.position() - posBeforePayload;
            
            // Debug
            System.out.printf("[Message] Serializado: type=%s, roverId=%d, seq=%d, payloadSize=%d%n",
                    type, roverId, seq, payloadSize);
            
            // Copiar dados
            byte[] data = new byte[buffer.position()];
            buffer.rewind();
            buffer.get(data);
            
            return data;
        }

        /** 
         * Desserializa mensagem (NOTA: type já foi lido pelo Transport!)
         * Buffer deve estar posicionado DEPOIS do byte type
         */
        public void deserialize(ByteBuffer buffer, T payloadInstance) {
            int initialPosition = buffer.position();
            
            // Header (type NÃO é lido aqui - já foi consumido pelo Transport!)
            this.roverId = buffer.getInt();    // 4 bytes
            this.seq = buffer.getInt();        // 4 bytes
            
            int headerSize = buffer.position() - initialPosition;
            int remainingForPayload = buffer.remaining();
            
            System.out.printf("[Message] Desserializando: type=%s, roverId=%d, seq=%d, headerSize=%d, remainingForPayload=%d%n",
                    type, roverId, seq, headerSize, remainingForPayload);
            
            // Payload
            this.payload = payloadInstance;
            this.payload.deserialize(buffer);
        }
    }
}

