package transport;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;

import common.Config;
import common.MessageFormat;
import common.MessageFormat.Message;
import common.payloads.AckPayload;
import common.payloads.AssignMissionPayload;
import common.payloads.HeartbeatPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.Payload;
import common.payloads.RequestMissionPayload;
import common.payloads.TelemetryPayload;

/**
 * Implementação UDP do Transport
 */
public class UdpTransport implements Transport {
    private DatagramSocket socket;

    @Override
    public void init(int localPort) throws IOException {
        socket = new DatagramSocket(localPort);
        System.out.println("[Transport] Iniciado na porta " + localPort);
    }

    @Override
    public void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException {
        if (socket == null || socket.isClosed()) {
            throw new IOException("Socket não disponível");
        }
        
        byte[] data = msg.serialize();
        DatagramPacket packet = new DatagramPacket(
                data, data.length, dest.getAddress(), dest.getPort());
        socket.send(packet);
    }

    @Override
    public ReceivedMessage receive(int timeoutMs) throws IOException {
        if (socket == null || socket.isClosed()) {
            throw new IOException("Socket não inicializado");
        }

        int oldTimeout = socket.getSoTimeout();
        socket.setSoTimeout(timeoutMs >= 0 ? timeoutMs : 0);

        try {
            byte[] buffer = new byte[Config.MAX_PACKET_SIZE];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            socket.receive(packet);

            if (packet.getLength() < Config.MIN_MESSAGE_SIZE) {
                System.err.println("[Transport] Pacote inválido (muito pequeno)");
                return null;
            }

            byte[] data = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), 0, data, 0, packet.getLength());

            // Deserialize the message using new byte array approach
            Payload payloadInstance = createPayloadInstance(data);
            Message<Payload> msg = new Message<>();
            msg.deserialize(data, payloadInstance);

            InetSocketAddress sender = new InetSocketAddress(
                    packet.getAddress(), packet.getPort());

            return new ReceivedMessage(msg, sender);

        } catch (SocketTimeoutException e) {
            return null;
        } catch (Exception e) {
            System.err.println("[Transport] Erro ao desserializar: " + e.getMessage());
            return null;
        } finally {
            socket.setSoTimeout(oldTimeout);
        }
    }

    /**
     * Creates the appropriate payload instance based on message type in data
     */
    private Payload createPayloadInstance(byte[] data) throws IOException {
        if (data.length < 4) {
            throw new IOException("Data too short to determine message type");
        }

        // Read message type from first 4 bytes (as int)
        int typeOrdinal = ((data[0] & 0xFF) << 24) |
                         ((data[1] & 0xFF) << 16) |
                         ((data[2] & 0xFF) << 8) |
                         ((data[3] & 0xFF));

        if (typeOrdinal < 0 || typeOrdinal >= MessageFormat.MessageType.values().length) {
            throw new IOException("Tipo inválido: " + typeOrdinal);
        }

        MessageFormat.MessageType type = MessageFormat.MessageType.values()[typeOrdinal];

        return switch (type) {
            case MSG_ACK -> new AckPayload();
            case MSG_REQUEST_MISSION -> new RequestMissionPayload();
            case MSG_ASSIGN_MISSION -> new AssignMissionPayload();
            case MSG_MISSION_PROGRESS -> new MissionProgressPayload();
            case MSG_MISSION_COMPLETE -> new MissionCompletePayload();
            case MSG_TELEMETRY -> new TelemetryPayload();
            case MSG_HEARTBEAT -> new HeartbeatPayload();
            default -> throw new IOException("Tipo não suportado: " + type);
        };
    }

    @Override
    public void close() {
        if (socket != null && !socket.isClosed()) {
            socket.close();
            System.out.println("[Transport] Socket fechado");
        }
    }
}
