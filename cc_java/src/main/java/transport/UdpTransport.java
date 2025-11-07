package transport;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.Arrays;

import common.MessageFormat;
import common.MessageFormat.Message;
import common.payloads.AckPayload;
import common.payloads.AssignMissionPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.Payload;
import common.payloads.RequestMissionPayload;
import common.payloads.TelemetryPayload;

/**
 * Implementação UDP do Transport com validações robustas
 */
public class UdpTransport implements Transport {
    private DatagramSocket socket;
    private static final int MAX_PACKET_SIZE = 2048;
    private static final int MIN_MESSAGE_SIZE = 5; // 1 (type) + 4 (seq) + 4 (roverId) + 4 (seq)

    @Override
    public void init(int localPort) throws IOException {
        socket = new DatagramSocket(localPort);
        System.out.println("[Transport] UDP socket iniciado na porta " + localPort);
    }

    @Override
    public void send(Message<? extends Payload> msg, InetSocketAddress dest) throws IOException {
        if (socket == null || socket.isClosed()) {
            throw new IOException("Socket não está disponível");
        }
        byte[] data = msg.serialize();
        System.out.println("[Rover] Bytes a enviar: " + Arrays.toString(data));

        DatagramPacket packet = new DatagramPacket(
                data, data.length, dest.getAddress(), dest.getPort());
        socket.send(packet);

        System.out.printf("[Transport] Enviada mensagem tipo=%s seq=%d para %s%n",
                msg.type, msg.seq, dest);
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

        // Validar tamanho mínimo
        if (packet.getLength() < MIN_MESSAGE_SIZE) {
            System.err.println("[Transport] Pacote muito pequeno: " + packet.getLength() + " bytes");
            return null;
        }

        // Copiar apenas dados válidos
        byte[] data = new byte[packet.getLength()];
        System.arraycopy(packet.getData(), 0, data, 0, packet.getLength());
        ByteBuffer bb = ByteBuffer.wrap(data);

        System.out.println("[Transport] Bytes recebidos: " + Arrays.toString(data));

        // Ler tipo
        byte typeByte = bb.get();
        
        // Validar tipo
        if (typeByte < 0 || typeByte >= MessageFormat.MessageType.values().length) {
            throw new IOException("Tipo de mensagem inválido: " + typeByte);
        }
        
        MessageFormat.MessageType type = MessageFormat.MessageType.values()[typeByte];

        // Factory de payloads
        Payload payload = createPayload(type);

        // Desserializar mensagem
        Message<Payload> msg = new Message<>();
        msg.type = type; // Definir type ANTES de desserializar (já foi consumido)
        msg.deserialize(bb, payload);

        InetSocketAddress sender = new InetSocketAddress(
                packet.getAddress(), packet.getPort());

        System.out.printf("[Transport] Recebida mensagem tipo=%s seq=%d roverId=%d de %s%n",
                msg.type, msg.seq, msg.roverId, sender);

        return new ReceivedMessage(msg, sender);

    } catch (SocketTimeoutException e) {
        return null; // Timeout esperado
    } catch (BufferUnderflowException e) {
        System.err.println("[Transport] Erro ao desserializar: buffer insuficiente");
        System.err.println("[Transport] Detalhes: " + e.getMessage());
        return null;
    } catch (IOException e) {
        System.err.println("[Transport] Erro ao receber: " + e.getMessage());
        throw new IOException("Erro ao processar mensagem", e);
    } finally {
        socket.setSoTimeout(oldTimeout);
    }
}

    /**
     * Factory method para criar payload baseado no tipo
     */
    private Payload createPayload(MessageFormat.MessageType type) throws IOException {
        return switch (type) {
            case MSG_ACK -> new AckPayload();
            case MSG_REQUEST_MISSION -> new RequestMissionPayload();
            case MSG_ASSIGN_MISSION -> new AssignMissionPayload();
            case MSG_MISSION_PROGRESS -> new MissionProgressPayload();
            case MSG_MISSION_COMPLETE -> new MissionCompletePayload();
            case MSG_TELEMETRY -> new TelemetryPayload();
            default -> throw new IOException("Tipo não suportado: " + type);
        };
    }

    @Override
    public void close() {
        if (socket != null && !socket.isClosed()) {
            socket.close();
            System.out.println("[Transport] Socket UDP fechado");
        }
    }

    public boolean isActive() {
        return socket != null && !socket.isClosed();
    }

    public int getLocalPort() {
        return socket != null ? socket.getLocalPort() : -1;
    }
}