package common.payloads;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import common.MessageFormat.RoverStatus;

public class MissionProgressPayload implements Payload {
    public int missionId;
    public int progressPercent;
    public RoverStatus status;
    public String summary;  // NOVO CAMPO

    public MissionProgressPayload() {
        this.summary = "";
    }

    public MissionProgressPayload(int missionId, int progressPercent, RoverStatus status, String summary) {
        this.missionId = missionId;
        this.progressPercent = progressPercent;
        this.status = status;
        this.summary = summary != null ? summary : "";
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(missionId);
        buffer.putInt(progressPercent);
        buffer.putInt(status.ordinal());

        // Serializar string (length + bytes UTF-8)
        byte[] bytes = summary.getBytes(StandardCharsets.UTF_8);
        buffer.putInt(bytes.length);
        buffer.put(bytes);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        this.missionId = buffer.getInt();
        this.progressPercent = buffer.getInt();
        this.status = RoverStatus.values()[buffer.getInt()];

        int len = buffer.getInt();
        byte[] bytes = new byte[len];
        buffer.get(bytes);
        this.summary = new String(bytes, StandardCharsets.UTF_8);
    }
}
