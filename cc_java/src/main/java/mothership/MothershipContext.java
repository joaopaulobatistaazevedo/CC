package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;

import common.MessageFormat.Message;
import common.MessageFormat.MessageType;
import common.payloads.Payload;
import protocol.ProtocolContext;
import transport.Transport;
import transport.UdpTransport;

/**
 * Contexto principal da Nave-Mãe
 */
public class MothershipContext {

    private final int port; // porta da nave-mãe
    private final ProtocolContext protocol; // protocolo de comunicação
    private final RoverManager roverManager; // gestor de rovers
    private final MissionManager missionManager; // gestor de missões

    private final Map<MessageType, MessageHandler<? extends Payload>> handlers; // map de handlers
    private boolean running; // flag de execução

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

            // SEMPRE enviar ACK primeiro (exceto para ACKs)
            if (received.message.type != MessageType.MSG_ACK) {
                int roverId = received.message.roverId;
                protocol.sendAckForMessage(received.message, received.sender, roverId);
            }

            // Procurar handler apropriado
            MessageHandler<? extends Payload> handler = handlers.get(received.message.type);
            if (handler != null) {
                try {
                    // Cast seguro porque o handler foi registrado com o tipo correto
                    @SuppressWarnings("unchecked")
                    MessageHandler<Payload> typedHandler = (MessageHandler<Payload>) handler;

                    @SuppressWarnings("unchecked")
                    Message<Payload> typedMessage = (Message<Payload>) received.message;

                    typedHandler.handle(this, typedMessage, received.sender);
                } catch (IOException | ClassCastException e) {
                    System.err.println("[Nave-Mãe] Erro ao processar mensagem: " + e.getMessage());
                    // e.printStackTrace();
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
    }

    /**
     * Extrai rover ID da mensagem
     */
    // private int extractRoverId(Message<?> msg) {
    // return msg.roverId;
    // }

    /**
     * Interface para handlers de mensagens
     */
    public interface MessageHandler<T extends Payload> {
        void handle(MothershipContext ctx, Message<T> msg, InetSocketAddress sender) throws IOException;
    }

}