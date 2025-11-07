package common.payloads;

import common.MessageFormat.RoverStatus;

import java.nio.ByteBuffer;

public class MissionProgressPayload implements Payload {
    public int progressPercent;
    public RoverStatus status;

    public MissionProgressPayload() {
    }

    public MissionProgressPayload(int roverId, int progressPercent, RoverStatus status) {
        this.progressPercent = progressPercent;
        this.status = status;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(progressPercent);
        buffer.putInt(status.ordinal()); // enum como int
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        progressPercent = buffer.getInt();
        status = RoverStatus.values()[buffer.getInt()];
    }
}
