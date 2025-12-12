package protocol;

import java.io.IOException;
import java.net.InetSocketAddress;

import common.payloads.TelemetryPayload;
import transport.TCPClient;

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
        byte[] idBytes = new byte[4];
        idBytes[0] = (byte)(roverId >>> 24);
        idBytes[1] = (byte)(roverId >>> 16);
        idBytes[2] = (byte)(roverId >>> 8);
        idBytes[3] = (byte)(roverId);
        transport.send(idBytes);
    }

    // envia TelemetryPayload serializado
    public void sendTelemetry(TelemetryPayload msg) throws IOException {
        byte[] data = msg.serialize();
        transport.send(data);
    }

    public void close() {
        transport.closeConnection();
    }
}