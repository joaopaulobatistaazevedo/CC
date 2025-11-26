package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;

import common.Config;
import common.MessageFormat.Message;
import common.MessageFormat.MessageType;
import common.payloads.Payload;
import mothership.RoverManager.RoverInfo;
import protocol.ProtocolContext;
import transport.Transport;
import transport.UdpTransport;

/**
 * Contexto principal da Nave-Mãe (Thread-Safe)
 */
public class MothershipContext {

    private final int port;
    private final ProtocolContext protocol;
    private final RoverManager roverManager;
    private final MissionManager missionManager;
    private final TelemetryManager telemetryManager;

    private final Map<MessageType, MessageHandler<? extends Payload>> handlers;
    private volatile boolean running;
    private final Object messageProcessingLock = new Object();

    public MothershipContext(int port, int ackTimeoutSec, int maxRetries) throws IOException {
        this.port = port;
        this.handlers = new HashMap<>();
        this.running = true;

        Transport transport = new UdpTransport();
        transport.init(port);

        this.protocol = new ProtocolContext(transport, ackTimeoutSec, maxRetries);
        this.roverManager = new RoverManager();
        this.missionManager = new MissionManager(roverManager);
        this.telemetryManager = new TelemetryManager(Config.MOTHERSHIP_TCP_PORT, roverManager);
    }

    public ProtocolContext getProtocol() {
        return protocol;
    }

    public RoverManager getRoverManager() {
        return roverManager;
    }

    public MissionManager getMissionManager() {
        return missionManager;
    }

    public void registerHandler(MessageType type, MessageHandler<? extends Payload> handler) {
        handlers.put(type, handler);
    }

    public void run() throws IOException {
        System.out.println("[Nave-Mãe] Servidor iniciado na porta " + port);

        while (running) {
            Transport.ReceivedMessage received = protocol.receive(-1);

            if (received == null) {
                continue;
            }
            
            synchronized (messageProcessingLock) {
                int roverId = received.message.roverId;
                RoverInfo rover = roverManager.findRover(roverId);
            
                // ========== DEBUG: VER O QUE ESTÁ A ACONTECER ==========
                System.out.println("\n[DEBUG] ═════════════════════════════════");
                System.out.println("[DEBUG] Mensagem recebida:");
                System.out.println("[DEBUG]   Tipo: " + received.message.type);
                System.out.println("[DEBUG]   Rover: " + roverId);
                System.out.println("[DEBUG]   Seq: " + received.message.seq);
                if (rover != null) {
                    System.out.println("[DEBUG]   LastSeq guardado: " + rover.getLastSeqFromRover());
                    System.out.println("[DEBUG]   Rover registado: " + rover.isRegistered());
                } else {
                    System.out.println("[DEBUG]   Rover: NULL");
                }
                System.out.println("[DEBUG] ═════════════════════════════════\n");
                // ======================================================
            
                if (rover == null && received.message.type != MessageType.MSG_REQUEST_MISSION) {
                    System.out.println("[Nave-Mãe] Mensagem recebida de rover desconhecido " + roverId);
                    continue;
                }
            
                // Enviar ACK primeiro (exceto para ACKs)
                if (received.message.type != MessageType.MSG_ACK) {
                    if (rover != null) {
                        // Verificar mensagem duplicada
                        System.out.println("[DEBUG] Verificando duplicada... seq=" + received.message.seq + 
                                         ", lastSeq=" + rover.getLastSeqFromRover());
                        
                        boolean isNew = rover.updateLastSeqFromRoverIfGreater(received.message.seq);
                        
                        System.out.println("[DEBUG] updateLastSeqFromRoverIfGreater retornou: " + isNew);
                        System.out.println("[DEBUG] LastSeq DEPOIS: " + rover.getLastSeqFromRover());
                        
                        if (!isNew) {
                            System.out.println("⚠️⚠️⚠️ [Nave-Mãe] DUPLICADA DETECTADA E IGNORADA! Rover " +
                                    roverId + " (tipo=" + received.message.type + 
                                    ", seq=" + received.message.seq + ") ⚠️⚠️⚠️");
                            int seq = rover.incrementLastSeqSent();
                            protocol.sendAckForMessage(received.message, received.sender, roverId, seq);
                            continue;  // ← DEVE PARAR AQUI!
                        }
                        
                        System.out.println("[DEBUG] ✅ Mensagem NOVA - vai processar");
                        int seq = rover.incrementLastSeqSent();
                        protocol.sendAckForMessage(received.message, received.sender, roverId, seq);
                    } else {
                        protocol.sendAckForMessage(received.message, received.sender, roverId, 0);
                    }
                }
            
                // Processar mensagem (só chega aqui se NÃO for duplicada)
                MessageHandler<? extends Payload> handler = handlers.get(received.message.type);
                if (handler != null) {
                    try {
                        @SuppressWarnings("unchecked")
                        MessageHandler<Payload> typedHandler = (MessageHandler<Payload>) handler;
            
                        @SuppressWarnings("unchecked")
                        Message<Payload> typedMessage = (Message<Payload>) received.message;
            
                        typedHandler.handle(this, typedMessage, received.sender);
                    } catch (IOException | ClassCastException e) {
                        System.err.println("[Nave-Mãe] Erro ao processar mensagem: " + e.getMessage());
                    }
                } else {
                    System.out.println("[Nave-Mãe] Mensagem não tratada (tipo " +
                            received.message.type + ")");
                }
            }
        }
    }

    public void stop() {
        running = false;
        protocol.close();
        telemetryManager.shutdown();
    }

    public interface MessageHandler<T extends Payload> {
        void handle(MothershipContext ctx, Message<T> msg, InetSocketAddress sender) throws IOException;
    }
}