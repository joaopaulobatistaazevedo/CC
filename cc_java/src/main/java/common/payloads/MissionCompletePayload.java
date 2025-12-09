package common.payloads;

import java.nio.charset.StandardCharsets;

public class MissionCompletePayload implements Payload {
    public int missionId;
    public int result; // 0=SUCCESS, 1=FAIL
    public String summary;

    private static final int MAX_SUMMARY = 256;

    public MissionCompletePayload() {
        summary = "";
    }

    public MissionCompletePayload(int missionId, int result, String summary) {
        this.missionId = missionId;
        this.result = result;
        this.summary = summary;
    }

    @Override
    public byte[] serialize() {
        byte[] summaryBytes = summary.getBytes(StandardCharsets.UTF_8);

        int len = Math.min(summaryBytes.length, MAX_SUMMARY);

        // total: 4 + 4 + MAX_SUMMARY
        byte[] data = new byte[8 + MAX_SUMMARY];

        int p = 0;

        // missionId
        writeInt(missionId, data, p);
        p += 4;

        // result
        writeInt(result, data, p);
        p += 4;

        // summary truncated/padded to MAX_SUMMARY
        System.arraycopy(summaryBytes, 0, data, p, len);

        // padding already zero because byte[] defaults to zeros
        // but if you want explicitly:
        // Arrays.fill(data, p + len, p + MAX_SUMMARY, (byte)0);

        return data;
    }


    @Override
    public void deserialize(byte[] data) {
        int p = 0;

        // missionId
        missionId = readInt(data, p);
        p += 4;

        // result
        result = readInt(data, p);
        p += 4;

        // read MAX_SUMMARY bytes
        byte[] summaryBytes = new byte[MAX_SUMMARY];
        System.arraycopy(data, p, summaryBytes, 0, MAX_SUMMARY);
        p += MAX_SUMMARY;

        // find null terminator or end
        int len = 0;
        while (len < MAX_SUMMARY && summaryBytes[len] != 0) {
            len++;
        }

        summary = new String(summaryBytes, 0, len, StandardCharsets.UTF_8);
    }
}

