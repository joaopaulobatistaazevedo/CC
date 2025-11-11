package common.payloads;

import java.nio.ByteBuffer;

import common.MessageFormat.MessageType;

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
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(missionId);
        buffer.put((byte) refType.ordinal()); // 1 byte 
        buffer.putInt(refId);                  // 4 bytes 
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        this.missionId = buffer.getInt();
        refType = MessageType.values()[buffer.get() & 0xFF]; // 1 byte 
        refId = buffer.getInt();                              // 4 bytes 
    }
}