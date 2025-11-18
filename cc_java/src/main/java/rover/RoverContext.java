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
import common.locations.Coord;
import common.payloads.*;
import protocol.ProtocolContext;
import protocol.ProtocoloTSClient;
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
    private final TelemetryState telemetryState;
    private final TelemetryStream telemetryStream;
    private final InetSocketAddress mothershipAddr;
    private final Map<MessageType, MessageHandler<? extends Payload>> handlers;
    private boolean running;
    private int lastSeqFromServer;
    private int lastSeqSent;


//     private long lastHeartbeatTime = System.currentTimeMillis();
// private static final int HEARTBEAT_TIMEOUT = 10000; // 10 segundos



    public RoverContext(int roverId, int roverPort, List<RoverCapability> capabilitiesArray, int capCount,
            String mothershipIp, int mothershipPort) throws IOException {
        this.roverId = roverId;

        this.capabilities = new ArrayList<>();
        for (int i = 0; i < capCount; i++) {
            this.capabilities.add(capabilitiesArray.get(i));
        }

        this.handlers = new HashMap<>();
        this.running = true;


        this.lastSeqFromServer = 0; // última seq recebida do servidor
        this.lastSeqSent = 0;    // última seq enviada ao servidor

        Transport transport = new UdpTransport();
        transport.init(roverPort);
        this.protocol = new ProtocolContext(transport, 10, 5);

        this.telemetryState = new TelemetryState();
        this.mothershipAddr = new InetSocketAddress(mothershipIp, mothershipPort);
        ProtocoloTSClient protoTS = new ProtocoloTSClient(roverId, mothershipAddr);
        this.telemetryStream = new TelemetryStream(roverId, telemetryState, protoTS);
        this.telemetryStream.start();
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
        RequestMissionPayload payload = new RequestMissionPayload(RoverStatus.STATUS_READY,capabilities);

        lastSeqSent++;

        Message<RequestMissionPayload> msg = new Message<>(
                MessageType.MSG_REQUEST_MISSION,
                roverId,
                lastSeqSent,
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
        lastSeqSent++;
        AckPayload payload = new AckPayload();
        payload.refType = MessageType.MSG_ASSIGN_MISSION;
        payload.refId = seq;

        Message<AckPayload> msg = new Message<>(
                MessageType.MSG_ACK,
                roverId,
                lastSeqSent,
                payload);

        protocol.send(msg, mothershipAddr);
        System.out.println("[Rover " + roverId + "] ACK enviado para missão " + seq);
    }

    /**
     * Envia progresso de missão
     */
    public boolean sendProgress(int missionId, int percent, String summary) throws IOException {
        lastSeqSent++;
        MissionProgressPayload payload = new MissionProgressPayload(
                missionId,
                percent,
                RoverStatus.STATUS_BUSY,
                summary);

        Message<MissionProgressPayload> msg = new Message<>(
                MessageType.MSG_MISSION_PROGRESS,
                roverId,
                lastSeqSent,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, false);
    }

    /**
     * Envia conclusão de missão
     */
    public boolean sendComplete(int missionId, String summary) throws IOException {
        lastSeqSent++;
        MissionCompletePayload payload = new MissionCompletePayload(
                missionId,
                0, // 0 = SUCCESS
                summary);

        Message<MissionCompletePayload> msg = new Message<>(
                MessageType.MSG_MISSION_COMPLETE,
                roverId,
                lastSeqSent,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, true);
    }

    public void updateTelemetryState(Coord pos,
                                     RoverStatus status,
                                     float battery,
                                     float speed,
                                     boolean moving) {
        telemetryState.update(pos, status, battery, speed, moving);
    }

    public void setPosition(Coord pos) {
        telemetryState.setPosition(pos);
    }

    public void setStatus(RoverStatus status) {
        telemetryState.setStatus(status);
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

        // startHeartbeatMonitor();

        while (running) {
            ReceivedMessage received = protocol.receive(-1);

            if (received == null)
                continue;

            if (!received.sender.equals(mothershipAddr)) {
                continue;
            }

            // if (received.message.type == MessageType.MSG_HEARTBEAT) {
            //     lastHeartbeatTime = System.currentTimeMillis(); // atualiza heartbeat
            //     continue; // ignora resto do processamento
            // }

            if (received.message.type != MessageType.MSG_ACK) {


                if (received.message.seq <= lastSeqFromServer) {
                    System.out.println("[Rover " + roverId + "] Mensagem duplicada ou fora de ordem (seq=" + received.message.seq + ")");
                    sendAck(received.message.seq); // confirma recepção mesmo assim
                    continue;
                }
                lastSeqFromServer = received.message.seq;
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
        telemetryStream.stop();
        System.out.println("[Rover " + roverId + "] Encerrado");
    }

    public interface MessageHandler<T extends Payload> {
        void handle(RoverContext ctx, Message<T> msg) throws IOException;
    }


    /** Thread que desliga o rover se não receber nada há muito tempo */
    // private void startHeartbeatMonitor() {
    //     new Thread(() -> {
    //         while (running) {
    //             long agora = System.currentTimeMillis();
    //             if (agora - lastHeartbeatTime > 15000) { // 15 segundos sem contacto
    //                 System.err.println("[Rover " + roverId + "] Ligação perdida com a Nave-Mãe! A desligar...");
    //                 protocol.close(); // fecha sockets
    //                 Runtime.getRuntime().halt(1);
    //                 break;
    //             }

    //             try {
    //                 Thread.sleep(2000); // verifica a cada 2s
    //             } catch (InterruptedException ignored) {}
    //         }
    //     }).start();
    // }
}