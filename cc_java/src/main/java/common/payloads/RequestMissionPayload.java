package common.payloads;

import java.util.ArrayList;
import java.util.List;

import common.message.RoverCapability;
import common.message.RoverStatus;

/**
 * Payload de pedido de missão.
 */
public class RequestMissionPayload implements Payload {
    public RoverStatus status;
    public List<RoverCapability> capabilities;
    public static final int MAX_ROVER_CAPS = 8;

    public RequestMissionPayload() {
        capabilities = new ArrayList<>();
    }

    public RequestMissionPayload(RoverStatus status, List<RoverCapability> capabilities) {
        this.status = status;
        this.capabilities = capabilities;
    }

    @Override
    public byte[] serialize() {
        int p = 0;
        int capCount = Math.min(capabilities.size(), MAX_ROVER_CAPS);

        byte[] data = new byte[2 + MAX_ROVER_CAPS];

        // status como int armazenado em 1 byte
        int statusInt = status.getCode();
        data[p++] = (byte) statusInt;

        // número de capacidades como int armazenado em 1 byte
        int countInt = capCount;
        data[p++] = (byte) countInt;

        // capacidades
        for (int i = 0; i < MAX_ROVER_CAPS; i++) {
            int code = (i < capCount) ? capabilities.get(i).getCode() : 0;
            data[p++] = (byte) code;
        }

        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        int length = data.length;

        if (length < 2) {
            throw new IllegalArgumentException("Not enough data for RequestMissionPayload");
        }

        int p = 0;
        int end = length;

        // byte de status
        int statusInt = data[p++] & 0xFF;

        RoverStatus[] values = RoverStatus.values();
        if (statusInt >= values.length) {
            throw new IllegalArgumentException("Invalid RoverStatus ordinal: " + statusInt);
        }
        status = values[statusInt];

        // byte de número de capacidades
        if (p + 1 > end) {
            throw new IllegalArgumentException("Not enough data for capability count");
        }
        int capCount = data[p++] & 0xFF;

        // Leitura das capacidades
        capabilities = new ArrayList<>();

        int bytesRemaining = end - p;
        int capsWeCanRead = Math.min(capCount, MAX_ROVER_CAPS);
        int bytesToRead = Math.min(capsWeCanRead, bytesRemaining);

        for (int i = 0; i < bytesToRead; i++) {
            int code = data[p++] & 0xFF;
            if (code != 0) {
                capabilities.add(RoverCapability.fromCode(code));
            }
        }

        int paddingToSkip = Math.min(MAX_ROVER_CAPS - bytesToRead, end - p);
        p += paddingToSkip;
    }

    @Override
    public String toString() {
        return "RequestMissionPayload{" +
                "status=" + status +
                ", capabilities=" + capabilities +
                '}';
    }

}