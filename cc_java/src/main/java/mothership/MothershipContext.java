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
 * Contexto principal da Nave-Mãe
 */
public class MothershipContext {

    private final int port;
    private final ProtocolContext protocol;
    private final RoverManager roverManager;
    private final MissionManager missionManager;
    private final TelemetryManager telemetryManager;

    private final Map<MessageType, MessageHandler<? extends Payload>> handlers;
    private boolean running;

    public MothershipContext(int port, int ackTimeoutSec, int maxRetries) throws IOException {
        this.port = port;
        this.handlers = new HashMap<>();
        this.running = true;

        // Criar e inicializar transport
        Transport transport = new UdpTransport();
        transport.init(port);

        // Criar protocolo
        this.protocol = new ProtocolContext(transport, ackTimeoutSec, maxRetries);

        // Criar gestores
        this.roverManager = new RoverManager();
        this.missionManager = new MissionManager(roverManager);

        // Cria e inicia o gestor da telemetria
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

    /**
     * Registra handler para tipo de mensagem
     */
    public void registerHandler(MessageType type, MessageHandler<? extends Payload> handler) {
        handlers.put(type, handler);
    }

    /**
     * Loop principal da nave-mãe
     */
    public void run() throws IOException {
        System.out.println("[Nave-Mãe] Servidor iniciado na porta " + port);

        while (running) {
            Transport.ReceivedMessage received = protocol.receive(-1); // Bloqueante

            if (received == null) {
                continue;
            }
            
            int roverId = received.message.roverId;
            RoverInfo rover = roverManager.findRover(roverId);

            // System.out.println("[DEBUG] Mensagem recebida: type=" + received.message.type + 
            //        ", roverId=" + roverId + ", sender=" + received.sender);

            if (rover == null && received.message.type != MessageType.MSG_REQUEST_MISSION) {
                System.out.println("[Nave-Mãe] Mensagem recebida de rover desconhecido " + roverId);
                continue;
            }

            // Enviar ACK primeiro (exceto para ACKs)
            if (received.message.type != MessageType.MSG_ACK) {
                
                if (rover != null) {
                    // Verificar mensagem duplicada ou fora de ordem
                    if (received.message.seq <= rover.lastSeqFromRover) {
                        System.out.println("[Nave-Mãe] Mensagem duplicada ou fora de ordem de Rover " + 
                                         roverId + " (seq=" + received.message.seq + ")");
                        protocol.sendAckForMessage(received.message, received.sender, roverId, rover.lastSeqSent);
                        continue;
                    }
                    rover.lastSeqFromRover = received.message.seq;
                    rover.lastSeqSent++;

                    protocol.sendAckForMessage(received.message, received.sender, roverId, rover.lastSeqSent);
                } else {
                    // Rover novo (MSG_REQUEST_MISSION) - enviar ACK com seq inicial
                    protocol.sendAckForMessage(received.message, received.sender, roverId, 0);
                }
            }

            // Procurar handler apropriado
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

    /**
     * Para a nave-mãe
     */
    public void stop() {
        running = false;
        protocol.close();
        telemetryManager.shutdown();
    }

    /**
     * Interface para handlers de mensagens
     */
    public interface MessageHandler<T extends Payload> {
        void handle(MothershipContext ctx, Message<T> msg, InetSocketAddress sender) throws IOException;
    }
}