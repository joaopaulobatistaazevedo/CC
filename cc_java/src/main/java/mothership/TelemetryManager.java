package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import common.payloads.TelemetryPayload;
import mothership.RoverManager.RoverInfo;
import protocol.ProtocoloTSServer;
import transport.TCPServer;

/**
 * Gestor da telemetria recebida via TCP para a Nave-Mãe
 */
public class TelemetryManager implements TCPServer.MessageHandler {
    private final RoverManager roverManager;
    private final TCPServer server;

    // ligacao TCP -> roverId (depois do handshake)
    private final Map<Integer, Integer> connectionToRover = new ConcurrentHashMap<>();

    public TelemetryManager(int port, RoverManager roverManager) throws IOException {
        this.roverManager = roverManager;
        this.server = new TCPServer(this);
        this.server.start(port);

        System.out.println("[TelemetryManager] Listening for telemetry on port " + port);
    }

    // Callbacks do TCPServer
    // ===========================================================
    @Override
    public void onConnectionOpened(int connectionId, InetSocketAddress address) {
        System.out.println("[TelemetryManager] New TCP connection " +
                connectionId + " from " + address);
        // Ainda não sabemos o roverId desta connection.
    }

    // onMessageReceived atribui os dados do pacote para a telemetria correspondente
    // através de RoverManager
    @Override
    public void onMessageReceived(int connectionId, byte[] data, InetSocketAddress address) {
        Integer roverId = connectionToRover.get(connectionId);

        if (roverId == null) {
            // Primeira mensagem: handshake com roverId (4 bytes)
            if (data.length != 4) {
                System.err.println("[TelemetryManager] Handshake inválido na conexão " +
                        connectionId + " do endereço " + address);
                server.closeConnection(connectionId);
                return;
            }

            int id = ((data[0]   & 0xFF) << 24) |
                     ((data[1] & 0xFF) << 16) |
                     ((data[2] & 0xFF) << 8)  |
                     ((data[3] & 0xFF));

            RoverInfo info = roverManager.findRover(id);
            if (info == null) { 
                System.out.println("[TelemetryManager] Rover " + id + 
                " conectou via telemetria antes do registo UDP. Aguardando...");
            
            // Regista temporariamente sem marcar como registado
            roverManager.registerRoverTemporary(id, address);
            info = roverManager.findRover(id);
            }

            connectionToRover.put(connectionId, id);
            roverManager.setConnected(id, address);

            System.out.println("[TelemetryManager] Rover " + id +
                    " associado à conexão " + connectionId);
            return;
        }

        // Já temos roverId associado a esta conexão -> telemetria
        try {
            TelemetryPayload payload = ProtocoloTSServer.decodeTelemetry(data);
            roverManager.updateTelemetry(roverId, payload);
        } catch (Exception e) {
            System.err.println("[TelemetryManager] Failed to decode telemetry from rover "
                    + roverId + " on connection " + connectionId + ": " + e.getMessage());
        }
    }

    @Override
    public void onConnectionClosed(int connectionId, InetSocketAddress address) {
        System.out.println("Connection closed, removing connectionID: " + connectionId);
        Integer roverId = connectionToRover.remove(connectionId);
        if (roverId != null) {
            roverManager.setDisconnected(roverId);
            System.out.println("[TelemetryManager] Rover " + roverId +
                    " disconnected (connection " + connectionId + ")");
        } else {
            System.out.println("[TelemetryManager] Unbound connection " +
                    connectionId + " closed (" + address + ")");
        }
    }

    // ===========================================================
    //  API pública
    // ===========================================================

    public void shutdown() {
        System.out.println("[TelemetryManager] Shutting down telemetry subsystem...");
        server.shutdown();
        connectionToRover.clear();
    }

    public boolean isRoverConnected(int roverId) {
        RoverManager.RoverInfo rover = roverManager.findRover(roverId);
        return rover != null && !rover.isWaiting();
        
    }
}
