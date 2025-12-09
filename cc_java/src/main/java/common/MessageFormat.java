package common;

import java.io.IOException;
import java.util.Arrays;

import common.payloads.AckPayload;
import common.payloads.AssignMissionPayload;
import common.payloads.HeartbeatPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.Payload;
import common.payloads.RequestMissionPayload;
import common.payloads.TelemetryPayload;

public class MessageFormat{
    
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
        STATUS_BUSY,
        STATUS_RECHARGING,
        STATUS_TRAVELING,
        STATUS_SLEEP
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
            //System.out.println("[Message] Serializando mensagem: " + this.toString());
            byte[] data = new byte[1024];
            
            writeInt(type.ordinal(), data, 0);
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
            this.type = MessageType.values()[typeOrdinal];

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