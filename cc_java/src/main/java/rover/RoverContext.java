package rover;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import common.Config;
import common.MessageFormat.Message;
import common.MessageFormat.MessageType;
import common.MessageFormat.RoverCapability;
import common.MessageFormat.RoverStatus;
import common.locations.Coord;
import common.payloads.AckPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.Payload;
import common.payloads.RequestMissionPayload;
import protocol.ProtocolContext;
import protocol.ProtocoloTSClient;
import transport.Transport;
import transport.Transport.ReceivedMessage;
import transport.UdpTransport;

/**
 * Contexto principal do Rover (Thread-Safe)
 */
public class RoverContext {

    private final int roverId;
    public final List<RoverCapability> capabilities;
    private final ProtocolContext protocol;
    private final TelemetryState telemetryState;
    private final TelemetryStream telemetryStream;
    private final InetSocketAddress mothershipAddr;
    private final Map<MessageType, MessageHandler<? extends Payload>> handlers;
    private volatile boolean running;
    private final AtomicInteger lastSeqFromServer;
    private final AtomicInteger lastSeqSent;

    // Controle de timeout thread-safe
    private final AtomicReference<Long> missionRequestTime;

    // Missão abortada para retomar após recarga
    private volatile Integer abortedMissionId;
    private volatile Object abortedMissionPayload;
    private volatile Integer abortedMissionProgress;

    public RoverContext(int roverId, int roverPort, List<RoverCapability> capabilitiesArray, int capCount,
        String mothershipIp, int mothershipPort) throws IOException {
    this.roverId = roverId;

    this.capabilities = new ArrayList<>();
    for (int i = 0; i < capCount; i++) {
        this.capabilities.add(capabilitiesArray. get(i));
    }

    this.handlers = new HashMap<>();
    this. running = true;

    this.lastSeqFromServer = new AtomicInteger(0);
    this. lastSeqSent = new AtomicInteger(0);
    this.missionRequestTime = new AtomicReference<>(null);

    Transport transport = new UdpTransport();
    transport.init(roverPort);
    this.protocol = new ProtocolContext(transport, Config.ACK_TIMEOUT_SECONDS, Config.MAX_RETRIES);

    this.telemetryState = new TelemetryState();
    
    // Endereço UDP para mensagens
    this.mothershipAddr = new InetSocketAddress(mothershipIp, mothershipPort);
    
    // ✅ CORREÇÃO: Endereço TCP separado para telemetria
    InetSocketAddress telemetryAddr = new InetSocketAddress(mothershipIp, Config.MOTHERSHIP_TCP_PORT);
    ProtocoloTSClient protoTS = new ProtocoloTSClient(roverId, telemetryAddr);
    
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

    public TelemetryState getTelemetryState() {
        return telemetryState;
    }

    // Métodos thread-safe para controle de timeout
    public void setWaitingForMission(boolean waiting) {
        if (waiting) {
            missionRequestTime.set(System.currentTimeMillis());
        } else {
            missionRequestTime.set(null);
        }
    }

    

    public boolean isWaitingForMission() {
        return missionRequestTime.get() != null;
    }

    public boolean hasMissionTimedOut() {
        Long startTime = missionRequestTime.get();
        if (startTime == null) return false;
        return (System.currentTimeMillis() - startTime) > Config.MISSION_TIMEOUT_MS;
    }

    public <T extends Payload> void registerHandler(MessageType type, MessageHandler<T> handler) {
        handlers.put(type, handler);
    }

    public boolean sendRequestMission() throws IOException {
        RequestMissionPayload payload = new RequestMissionPayload(RoverStatus.STATUS_READY, capabilities);

        int seq = lastSeqSent.incrementAndGet();

        Message<RequestMissionPayload> msg = new Message<>(
                MessageType.MSG_REQUEST_MISSION,
                roverId,
                seq,
                payload);

        boolean success = protocol.reliableSend(msg, mothershipAddr, true);

        if (success) {
            System.out.println("[Rover " + roverId + "] Pedido de missão enviado ✓");
        }

        return success;
    }

    public void sendAck(int seq) throws IOException {
        int mySeq = lastSeqSent.incrementAndGet();
        AckPayload payload = new AckPayload();
        payload.refType = MessageType.MSG_ASSIGN_MISSION;
        payload.refId = seq;

        Message<AckPayload> msg = new Message<>(
                MessageType.MSG_ACK,
                roverId,
                mySeq,
                payload);

        protocol.send(msg, mothershipAddr);
        System.out.println("[Rover " + roverId + "] ACK enviado para missão " + seq);
    }

    public boolean sendProgress(int missionId, int percent, String summary) throws IOException {
        int seq = lastSeqSent.incrementAndGet();
        MissionProgressPayload payload = new MissionProgressPayload(
                missionId,
                percent,
                RoverStatus.STATUS_BUSY,
                summary);

        Message<MissionProgressPayload> msg = new Message<>(
                MessageType.MSG_MISSION_PROGRESS,
                roverId,
                seq,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, false);
    }

    public boolean sendComplete(int missionId, String summary) throws IOException {
        int seq = lastSeqSent.incrementAndGet();
        MissionCompletePayload payload = new MissionCompletePayload(
                missionId,
                0,
                summary);

        Message<MissionCompletePayload> msg = new Message<>(
                MessageType.MSG_MISSION_COMPLETE,
                roverId,
                seq,
                payload);

        return protocol.reliableSend(msg, mothershipAddr, true);
    }

    public void setPosition(Coord pos) {
        telemetryState.setPosition(pos);
    }

    public void setStatus(RoverStatus status) {
        telemetryState.setStatus(status);
    }

    public void run() throws IOException {
        System.out.print("[Rover " + roverId + "] Capacidades: ");
        for (RoverCapability cap : capabilities) {
            System.out.print(cap.name() + " ");
        }
        System. out.println();
    
        // ✅ TENTAR VÁRIAS VEZES, NÃO DESISTIR
        int registerAttempts = 0;
        int maxRegisterAttempts = 3;
        boolean registered = false;
        
        while (! registered && registerAttempts < maxRegisterAttempts) {
            registerAttempts++;
            System.out.println("[Rover " + roverId + "] Tentativa de registo " + registerAttempts + "/" + maxRegisterAttempts);
            
            if (sendRequestMission()) {
                registered = true;
                System.out.println("[Rover " + roverId + "] Pedido de missão enviado ✓");
            } else {
                System. out.println("[Rover " + roverId + "] Falha no registo, tentando novamente.. .");
                try {
                    Thread.sleep(2000);  // Espera 2 segundos antes de tentar novamente
                } catch (InterruptedException e) {
                    Thread. currentThread().interrupt();
                }
            }
        }
    
        // ✅ CONTINUAR A ESCUTAR MESMO SE FALHOU O REGISTO
        // (a Nave-Mãe pode ter recebido o pedido mesmo sem ACK)
        System.out.println("[Rover " + roverId + "] Aguardando missões...\n");
        setWaitingForMission(true);

        while (running) {
            if (hasMissionTimedOut()) {
                RoverHandlers.AssignMissionHandler.handleMissionTimeout(this);
            }
        
            ReceivedMessage received = protocol.receive(1000);
        
            if (received == null) {
                continue;
            }
        
            if (!received.sender.equals(mothershipAddr)) {
                continue;
            }
        
            // Verificar duplicadas (exceto ACKs)
            if (received.message.type != MessageType.MSG_ACK) {
                int currentSeq = lastSeqFromServer.get();
                if (received.message.seq <= currentSeq) {
                    System.out.println("⚠️ [Rover " + roverId + "] MENSAGEM DUPLICADA ignorada " +
                            "(tipo=" + received.message.type + 
                            ", seq=" + received.message.seq + 
                            ", esperado > " + currentSeq + ")");
                    sendAck(received.message.seq); // Envia ACK mesmo para duplicadas
                    continue; // ← IGNORA a duplicada
                }
                lastSeqFromServer.set(received.message.seq);
            }
        
            // Processar mensagem (só chega aqui se NÃO for duplicada)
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

    public void updateTelemetryState(Coord pos, RoverStatus status, float battery, float speed, boolean moving) {
        telemetryState.update(pos, status, battery, speed, moving);
    }

    public void stop() {
        running = false;
        protocol.close();
        telemetryStream.stop();
        System.out.println("[Rover " + roverId + "] Encerrado");
    }


    public boolean isRunning() {
        return running;
    }

    // Métodos para gerenciar missão abortada
    public void setAbortedMission(int missionId, Object payload, int progress) {
        this.abortedMissionId = missionId;
        this.abortedMissionPayload = payload;
        this.abortedMissionProgress = progress;
    }

    public Integer getAbortedMissionId() {
        return abortedMissionId;
    }

    public Object getAbortedMissionPayload() {
        return abortedMissionPayload;
    }

    public Integer getAbortedMissionProgress() {
        return abortedMissionProgress;
    }

    public void clearAbortedMission() {
        this.abortedMissionId = null;
        this.abortedMissionPayload = null;
        this.abortedMissionProgress = null;
    }

    public boolean hasAbortedMission() {
        return abortedMissionId != null;
    }

    public interface MessageHandler<T extends Payload> {
        void handle(RoverContext ctx, Message<T> msg) throws IOException;
    }
}