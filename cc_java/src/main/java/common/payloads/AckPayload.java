package common.payloads;

import common.message.MessageType;

/**
 * Payload de reconhecimento de mensagem (ACK).
 */
public class AckPayload implements Payload {
    public int missionId=-1;
    public int refId;
    public MessageType refType;

    public AckPayload() {
    }

    public AckPayload(int refId, MessageType refType,  int missionId) {
        this.refId = refId;
        this.refType = refType;
        this.missionId = missionId;
    }

    @Override
    public byte[] serialize() {
        byte[] data = new byte[9];
        int p = 0;
        writeInt(missionId, data, p);
        p += 4;
        data[p++] = (byte) refType.getCode();
        writeInt(refId, data, p);
        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        int p = 0;
        missionId = readInt(data, p);
        p += 4;
        int ord = data[p++] & 0xFF;
        refType = MessageType.fromCode(ord);
        refId = readInt(data, p);
    }
}