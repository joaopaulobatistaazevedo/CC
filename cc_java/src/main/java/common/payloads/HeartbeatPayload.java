package common.payloads;

public class HeartbeatPayload implements Payload {
    @Override
    public byte[] serialize() {
        // vazio
        return null;
    }

    @Override
    public void deserialize(byte[] data) {
        // vazio
    }
}
