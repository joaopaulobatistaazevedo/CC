package protocol;

import common.payloads.TelemetryPayload;
import transport.TCPClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

public class ProtocoloTSClient {
    private final int roverId;
    private final TCPClient transport;

    public ProtocoloTSClient(int roverId, InetSocketAddress mothershipAddr) {
        this.roverId = roverId;
        this.transport = new TCPClient(mothershipAddr);
    }

    public void start() throws IOException {
        transport.connect();
        sendId();   // handshake ao ligar
    }

    // handshake: primeiro frame = roverId (4 bytes)
    private void sendId() throws IOException {
        ByteBuffer bb = ByteBuffer.allocate(4);
        bb.putInt(roverId);
        transport.send(bb.array());
    }

    // envia TelemetryPayload serializado
    public void sendTelemetry(TelemetryPayload msg) throws IOException {
        // Aqui usas o mesmo formato que o servidor espera
        ByteBuffer bb = ByteBuffer.allocate(32); // ou TelemetryPayload.BYTES, se tiveres
        msg.serialize(bb);
        transport.send(bb.array());
    }

    public void close() {
        transport.closeConnection();
    }
}
