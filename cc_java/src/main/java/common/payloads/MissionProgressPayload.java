package common.payloads;

import java.nio.ByteBuffer;

import common.MessageFormat.RoverStatus;

public class MissionProgressPayload implements Payload {
    public int missionId;
    public int progressPercent;
    public RoverStatus status;

    public MissionProgressPayload() {
    }

    public MissionProgressPayload(int missionId,int progressPercent, RoverStatus status) {
        this.missionId = missionId;
        this.progressPercent = progressPercent;
        this.status = status;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(missionId);
        buffer.putInt(progressPercent);
        buffer.putInt(status.ordinal()); // enum como int
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        this.missionId = buffer.getInt();
        progressPercent = buffer.getInt();
        status = RoverStatus.values()[buffer.getInt()];
    }
}
