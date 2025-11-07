package common.payloads;

import java.nio.ByteBuffer;

import common.MessageFormat.MessageType;

public class AckPayload implements Payload {
    public int refId;
    public MessageType refType;

    public AckPayload() {
    }

    public AckPayload(int refId, MessageType refType, int roverId) {
        this.refId = refId;
        this.refType = refType;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.put((byte) refType.ordinal()); // 1 byte 
        buffer.putInt(refId);                  // 4 bytes 
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        refType = MessageType.values()[buffer.get() & 0xFF]; // 1 byte 
        refId = buffer.getInt();                              // 4 bytes 
    }
}