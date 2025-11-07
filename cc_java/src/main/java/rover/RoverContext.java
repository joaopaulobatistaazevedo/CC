package rover;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import common.MessageFormat.Message;
import common.MessageFormat.MessageType;
import common.MessageFormat.RoverCapability;
import common.MessageFormat.RoverStatus;
import common.payloads.AckPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.Payload;
import common.payloads.RequestMissionPayload;
import protocol.ProtocolContext;
import transport.Transport;
import transport.Transport.ReceivedMessage;
import transport.UdpTransport;

/**
 * Contexto principal do Rover
 */
public class RoverContext {

    private final int roverId;
    public List<RoverCapability> capabilities;
    private final ProtocolContext protocol;
    private final InetSocketAddress mothershipAddr;
    private final Map<MessageType, MessageHandler<? extends Payload>> handlers;
    private boolean running;

    public RoverContext(int roverId, int roverPort, List<RoverCapability> capabilitiesArray, int capCount,
            String mothershipIp, int mothershipPort) throws IOException {
        this.roverId = roverId;

        this.capabilities = new ArrayList<>();
        for (int i = 0; i < capCount; i++) {
            this.capabilities.add(capabilitiesArray.get(i));
        }

        this.handlers = new HashMap<>();
        this.running = true;

        Transport transport = new UdpTransport();
        transport.init(roverPort);

        this.protocol = new ProtocolContext(transport, 10, 5);
        this.mothershipAddr = new InetSocketAddress(mothershipIp, mothershipPort);
    }

    public int getRoverId() {
        return roverId;
    }

    public List<RoverCapability> getCapabilities() {
        return capabilities;
    }

    public ProtocolContext getProtocol() {
        return protocol;
    }

    public InetSocketAddress getMothershipAddr() {
        return mothershipAddr;
    }

    /**
     * Registra um handler para um tipo de mensagem
     */
    public <T extends Payload> void registerHandler(MessageType type, MessageHandler<T> handler) {
        handlers.put(type, handler);
    }

    /**
     * Envia pedido de missão
     */
    public boolean sendRequestMission() throws IOException {
        RequestMissionPayload payload = new RequestMissionPayload(
                RoverStatus.STATUS_READY,
                capabilities);

        Message<RequestMissionPayload> msg = new Message<>(
                MessageType.MSG_REQUEST_MISSION,
                roverId,
                0, // REQUEST_MISSION sempre usa seq=0
                payload);

        boolean success = protocol.reliableSend(msg, mothershipAddr, true);

        if (success) {
            System.out.println("[Rover " + roverId + "] Pedido de missão enviado ✓");
        }

        return success;
    }

    /**
     * Envia ACK para missão atribuída
     */
    public void sendAck(int seq) throws IOException {
        AckPayload payload = new AckPayload();
        payload.refType = MessageType.MSG_ASSIGN_MISSION;
        payload.refId = seq;

        Message<AckPayload> msg = new Message<>(
                MessageType.MSG_ACK,
                roverId,
                0,
                payload);

        protocol.send(msg, mothershipAddr);
        System.out.println("[Rover " + roverId + "] ACK enviado para missão " + seq);
    }

    /**
     * Envia progresso de missão
     */
    public boolean sendProgress(int seq, int percent) throws IOException {
        MissionProgressPayload payload = new MissionProgressPayload(
                roverId,
                percent,
                RoverStatus.STATUS_BUSY);

        Message<MissionProgressPayload> msg = new Message<>(
                MessageType.MSG_MISSION_PROGRESS,
                roverId,
                seq,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, true);
    }

    /**
     * Envia conclusão de missão
     */
    public boolean sendComplete(int seq, String summary) throws IOException {
        MissionCompletePayload payload = new MissionCompletePayload(
                roverId,
                0, // 0 = SUCCESS
                summary);

        Message<MissionCompletePayload> msg = new Message<>(
                MessageType.MSG_MISSION_COMPLETE,
                roverId,
                seq,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, true);
    }

    /**
     * Loop principal do rover
     */
    public void run() throws IOException {
        System.out.print("[Rover " + roverId + "] Capacidades: ");
        for (RoverCapability cap : capabilities) {
            System.out.print(cap.name() + " ");
        }
        System.out.println();

        if (!sendRequestMission()) {
            System.out.println("[Rover " + roverId + "] ERRO: Não foi possível registar");
            return;
        }

        System.out.println("[Rover " + roverId + "] Aguardando missões...\n");

        while (running) {
            ReceivedMessage received = protocol.receive(-1);

            if (received == null)
                continue;

            if (!received.sender.equals(mothershipAddr)) {
                continue;
            }

            MessageHandler<? extends Payload> handler = handlers.get(received.message.type);
            if (handler != null) {
                try {
                    @SuppressWarnings("unchecked")
                    MessageHandler<Payload> typedHandler = (MessageHandler<Payload>) handler;

                    @SuppressWarnings("unchecked")
                    Message<Payload> typedMessage = (Message<Payload>) received.message;

                    typedHandler.handle(this, typedMessage);
                } catch (IOException e) {
                    System.err.println("[Rover " + roverId + "] Erro ao processar: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Para o rover
     */
    public void stop() {
        running = false;
        protocol.close();
        System.out.println("[Rover " + roverId + "] Encerrado");
    }

    public interface MessageHandler<T extends Payload> {
        void handle(RoverContext ctx, Message<T> msg) throws IOException;
    }
}