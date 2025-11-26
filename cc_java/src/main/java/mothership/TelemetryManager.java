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
 * Camada de aplicação/protocolo para telemetria.
 *
 * - Usa TCPServer como transporte genérico
 * - Handshake: primeira mensagem de cada ligação = int roverId (4 bytes)
 * - Associa connectionId -> roverId
 * - Decode TelemetryPayload e atualiza RoverManager
 */
public class TelemetryManager implements TCPServer.MessageHandler {
    // onMessageReceived atribui o data do pacote para a telemetria correspondente
    // através de RoverManager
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

    // ===========================================================
    //  Callbacks do TCPServer.MessageHandler
    // ===========================================================

    @Override
    public void onConnectionOpened(int connectionId, InetSocketAddress address) {
        System.out.println("[TelemetryManager] New TCP connection " +
                connectionId + " from " + address);
        // Ainda não sabemos o roverId desta connection.
    }

    @Override
    public void onMessageReceived(int connectionId, byte[] data, InetSocketAddress address) {
        Integer roverId = connectionToRover.get(connectionId);

        if (roverId == null) {
            // PRIMEIRA mensagem: handshake com roverId (4 bytes)
            if (data.length != 4) {
                System.err.println("[TelemetryManager] Invalid handshake on connection " +
                        connectionId + " from " + address + " (expected 4 bytes, got " + data.length + ")");
                server.closeConnection(connectionId);
                return;
            }

            ByteBuffer bb = ByteBuffer.wrap(data);
            int id = bb.getInt();

            RoverInfo info = roverManager.findRover(id);
            if (info == null) { 
                System.out.println("[TelemetryManager] Rover " + id + 
                " conectou via telemetria antes do registo UDP. Aguardando...");
            
            // Regista temporariamente SEM marcar como "registered"
            roverManager.registerRoverTemporary(id, address);
            info = roverManager.findRover(id);
            }

            connectionToRover.put(connectionId, id);
            roverManager.setConnected(id, address);

            System.out.println("[TelemetryManager] Rover " + id +
                    " associated to connection " + connectionId);
            return;
        }

        // Já temos roverId associado a esta connection -> isto é telemetria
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
