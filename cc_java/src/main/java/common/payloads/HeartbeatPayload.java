package common.payloads;

/**
 * Payload de heartbeat.
 */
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
