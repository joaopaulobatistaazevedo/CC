package protocol;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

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
        ByteBuffer bb = ByteBuffer.allocate(4);
        bb.putInt(roverId);
        transport.send(bb.array());
    }

    // envia TelemetryPayload serializado
    public void sendTelemetry(TelemetryPayload msg) throws IOException {
        // Coord(8) + floats(7*4=28) + int(4) + longs(2*8=16) = ~56 bytes
        ByteBuffer bb = ByteBuffer.allocate(128); // Margem de segurança
        msg.serialize(bb);
        
        // Enviar apenas os bytes escritos
        byte[] data = new byte[bb.position()];
        bb.flip();
        bb.get(data);
        
        transport.send(data);
    }

    public void close() {
        transport.closeConnection();
    }
}
