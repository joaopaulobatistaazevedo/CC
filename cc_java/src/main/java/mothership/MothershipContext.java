package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;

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

    private final int port; // porta da nave-mãe
    private final ProtocolContext protocol; // protocolo de comunicação
    private final RoverManager roverManager; // gestor de rovers
    private final MissionManager missionManager; // gestor de missões
    private final TelemetryManager telemetryManager;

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

        // Cria e inicia o gestor da telemetria
        // que refere ao roverManager com as infos que le do TCP
        this.telemetryManager = new TelemetryManager(port, roverManager);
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
        // startHeartbeatThread(protocol, roverManager); 

        while (running) {
            Transport.ReceivedMessage received = protocol.receive(-1); // Bloqueante

            if (received == null) {
                continue;
            }
            
            int roverId = received.message.roverId;
            RoverInfo rover = roverManager.findRover(roverId);


            if (rover == null && received.message.type != MessageType.MSG_REQUEST_MISSION) {
                System.out.println("[Nave-Mãe] Mensagem recebida de rover desconhecido " + roverId);
                continue; // ignora mensagens de rovers desconhecidos
            }

            //enviar ACK primeiro (exceto para ACKs)
            if (received.message.type  != MessageType.MSG_ACK) {
                
                if (rover != null) {
                
                // FAZER O CHECK DE MENSAGEM DUPLICADA OU FORA DE ORDEM
                if (received.message.seq <= rover.lastSeqFromRover) {
                    System.out.println("[Nave-Mãe] Mensagem duplicada ou fora de ordem de Rover " + roverId + " (seq=" + received.message.seq + ")");
                    protocol.sendAckForMessage(received.message, received.sender, roverId, rover.lastSeqSent); // confirma receção mesmo assim
                    continue; // ignora processamento
                }
                rover.lastSeqFromRover = received.message.seq;
                rover.lastSeqSent++;

                protocol.sendAckForMessage(received.message, received.sender, roverId, rover.lastSeqSent);
                } else {
                    // Rover novo (MSG_REQUEST_MISSION) - enviar ACK com seq inicial
                    // Nota: o rover será criado no handler logo a seguir
                    protocol.sendAckForMessage(received.message, received.sender, roverId, 0);
                }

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
     * Interface para handlers de mensagens
     */
    public interface MessageHandler<T extends Payload> {
        void handle(MothershipContext ctx, Message<T> msg, InetSocketAddress sender) throws IOException;
    }


    // private void startHeartbeatThread(ProtocolContext protocol, RoverManager roverManager) {
    //     new Thread(() -> {
    //         while (running) {
    //             for (RoverInfo rover : roverManager.getAllRovers()) {
    //                 try {
    //                      HeartbeatPayload payload = new HeartbeatPayload();
    //                     Message<Payload> heartbeatMsg = new Message<>(
    //                             MessageType.MSG_HEARTBEAT, // tipo exclusivo para heartbeat
    //                             rover.id,
    //                             0, // seq não relevante
    //                             payload // payload vazio
    //                     );
    //                     protocol.send(heartbeatMsg, rover.addr);
    //                     // System.out.println("[Nave-Mãe] Heartbeat enviado para Rover " + rover.id);
    //                 } catch (IOException e) {
    //                     System.err.println("[Nave-Mãe] Erro a enviar heartbeat: " + e.getMessage());
    //                 }
    //             }   
    
    //             try {
    //                 Thread.sleep(3000); // envia a cada 3s
    //             } catch (InterruptedException e) {
    //                 break;
    //             }
    //         }
    //     }).start();
    // }
    

    

}