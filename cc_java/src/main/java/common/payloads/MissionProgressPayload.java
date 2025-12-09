package common.payloads;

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
    public byte[] serialize() {
        byte[] summaryBytes = summary.getBytes(StandardCharsets.UTF_8);

        // 4 ints (4 bytes each) + size of string
        int total = 4 + 4 + 4 + 4 + summaryBytes.length;
        byte[] data = new byte[total];

        int p = 0;

        writeInt(missionId, data, p);         p += 4;
        writeInt(progressPercent, data, p);   p += 4;
        writeInt(status.ordinal(), data, p);  p += 4;

        writeInt(summaryBytes.length, data, p); 
        p += 4;

        System.arraycopy(summaryBytes, 0, data, p, summaryBytes.length);

        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        int p = 0;

        missionId = readInt(data, p);         p += 4;
        progressPercent = readInt(data, p);   p += 4;

        int statusOrdinal = readInt(data, p); p += 4;
        status = RoverStatus.values()[statusOrdinal];

        int len = readInt(data, p);           p += 4;

        // Validar length
        if (len < 0 || p + len > data.length) {
            throw new IllegalArgumentException("Invalid summary length: " + len);
        }

        byte[] bytes = new byte[len];
        System.arraycopy(data, p, bytes, 0, len);

        summary = new String(bytes, StandardCharsets.UTF_8);
    }
}
