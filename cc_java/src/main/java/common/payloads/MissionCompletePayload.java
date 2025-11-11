package common.payloads;

import java.nio.ByteBuffer;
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
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(missionId); 
        buffer.putInt(result);

        byte[] summaryBytes = summary.getBytes(StandardCharsets.UTF_8);
        int len = Math.min(summaryBytes.length, MAX_SUMMARY);
        buffer.put(summaryBytes, 0, len);

        // Preencher o resto com zeros
        for (int i = len; i < MAX_SUMMARY; i++) {
            buffer.put((byte) 0);
        }
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        this.missionId = buffer.getInt();
        result = buffer.getInt();

        byte[] summaryBytes = new byte[MAX_SUMMARY];
        buffer.get(summaryBytes);

        // Procurar terminador null ou fim
        int len = 0;
        while (len < MAX_SUMMARY && summaryBytes[len] != 0) {
            len++;
        }
        summary = new String(summaryBytes, 0, len, StandardCharsets.UTF_8);
    }
}
