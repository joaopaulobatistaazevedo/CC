package transport;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;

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
    private static final int MAX_PACKET_SIZE = 2048;
    private static final int MIN_MESSAGE_SIZE = 9; 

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
            byte[] buffer = new byte[MAX_PACKET_SIZE];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            socket.receive(packet);

            if (packet.getLength() < MIN_MESSAGE_SIZE) {
                System.err.println("[Transport] Pacote inválido (muito pequeno)");
                return null;
            }

            byte[] data = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), 0, data, 0, packet.getLength());
            ByteBuffer bb = ByteBuffer.wrap(data);

            byte typeByte = bb.get();
            
            if (typeByte < 0 || typeByte >= MessageFormat.MessageType.values().length) {
                throw new IOException("Tipo inválido: " + typeByte);
            }
            
            MessageFormat.MessageType type = MessageFormat.MessageType.values()[typeByte];
            Payload payload = createPayload(type);

            Message<Payload> msg = new Message<>();
            msg.type = type;
            msg.deserialize(bb, payload);

            InetSocketAddress sender = new InetSocketAddress(
                    packet.getAddress(), packet.getPort());

            return new ReceivedMessage(msg, sender);

        } catch (SocketTimeoutException e) {
            return null;
        } catch (BufferUnderflowException e) {
            System.err.println("[Transport] Erro ao desserializar");
            return null;
        } finally {
            socket.setSoTimeout(oldTimeout);
        }
    }

    private Payload createPayload(MessageFormat.MessageType type) throws IOException {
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