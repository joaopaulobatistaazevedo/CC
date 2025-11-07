package common.payloads;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.RoverCapability;
import common.MessageFormat.RoverStatus;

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
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(status.ordinal());
        buffer.put((byte) capabilities.size());
        
        for (int i = 0; i < MAX_ROVER_CAPS; i++) {
            int code = i < capabilities.size() ? capabilities.get(i).getCode() : 0;
            buffer.put((byte) code);
        }
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        if (buffer.remaining() < 5) {
            throw new BufferUnderflowException();
        }
        
        status = RoverStatus.values()[buffer.getInt()];
        int capCount = buffer.get() & 0xFF;
        
        capabilities = new ArrayList<>();
        
        int bytesToRead = Math.min(capCount, Math.min(MAX_ROVER_CAPS, buffer.remaining()));
        for (int i = 0; i < bytesToRead; i++) {
            int code = buffer.get() & 0xFF;
            if (code != 0) {
                capabilities.add(RoverCapability.fromCode(code));
            }
        }
        
        int remainingPadding = Math.min(MAX_ROVER_CAPS - bytesToRead, buffer.remaining());
        for (int i = 0; i < remainingPadding; i++) {
            buffer.get();
        }
    }
}