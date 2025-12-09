package common;

import java.nio.ByteBuffer;

import common.payloads.Payload;

public class MessageFormat {
    
    public enum MessageType {
        MSG_REQUEST_MISSION,
        MSG_ASSIGN_MISSION,
        MSG_MISSION_PROGRESS,
        MSG_MISSION_COMPLETE,
        MSG_ACK,
        MSG_TELEMETRY,
        MSG_HEARTBEAT
    }

    public enum RoverStatus {
        STATUS_READY,  
        STATUS_SLEEP,       
        STATUS_BUSY,
        STATUS_RECHARGING,
        STATUS_TRAVELING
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
        TASK_CAPTURE_IMAGES,
        TASK_MAP_ZONE,
        TASK_COLLECT_SAMPLE,
        TASK_WEATHER_ANALYSIS
    }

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

        public byte[] serialize() {
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            
            buffer.put((byte) type.ordinal());
            buffer.putInt(roverId);
            buffer.putInt(seq);
            payload.serialize(buffer);
            
            byte[] data = new byte[buffer.position()];
            buffer.rewind();
            buffer.get(data);
            
            return data;
        }

        public void deserialize(ByteBuffer buffer, T payloadInstance) {
            this.roverId = buffer.getInt();
            this.seq = buffer.getInt();
            this.payload = payloadInstance;
            this.payload.deserialize(buffer);
        }
    }
}