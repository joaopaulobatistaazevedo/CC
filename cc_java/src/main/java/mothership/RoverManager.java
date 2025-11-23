package mothership;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import common.MessageFormat.MissionTask;
import common.MessageFormat.RoverCapability;
import common.payloads.TelemetryPayload;

/**
 * Gestor de rovers registados e respetivo estado atual.
 */
public class RoverManager {

    private static final int MAX_ROVERS = 10;

    // mapa roverId -> info
    private final Map<Integer, RoverInfo> rovers;

    public RoverManager() {
        this.rovers = new ConcurrentHashMap<>();
    }

    /**
     * Obtém rover por ID (ou null se não existir / não registado).
     */
    public RoverInfo findRover(int roverId) {
        RoverInfo r = rovers.get(roverId);
        return (r != null && r.registered) ? r : null;
    }

    /**
     * Lista completa (cópia) dos rovers registados.
     */
    public List<RoverInfo> getAllRovers() {
        return List.copyOf(rovers.values());
    }

    /**
     * Regista um novo rover.
     */
    public void registerRover(int roverId, List<RoverCapability> caps, InetSocketAddress addr) {
        if (rovers.size() >= MAX_ROVERS) {
            System.out.println("[Nave-Mãe] Limite de rovers atingido");
            return;
        }

        RoverInfo rover = new RoverInfo();
        rover.id = roverId;
        rover.registered = false;
        if (caps != null) {
            rover.capabilities = List.copyOf(caps);
            rover.addr = addr;
            rover.registered = true;
            rover.waiting = true; // "à espera" de missão
            rover.lastSeqFromRover = 0;
            rover.lastSeqSent = 0;
            rover.lastTelemetry = null;
        }

        rovers.put(roverId, rover);

        System.out.println("[Nave-Mãe] Rover " + roverId + " registado com capacidades");
    }

    /**
     * Atualiza telemetria do rover.
     */
    public void updateTelemetry(int roverId, TelemetryPayload payload) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.lastTelemetry = payload;
            // System.out.println("Rover " + roverId + " Telemetry:\n" + r.lastTelemetry);
        }
    }

    /**
     * Marca rover como "conectado" na camada de telemetria.
     */
    public void setConnected(int roverId, InetSocketAddress addr) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.addr = addr;
            r.waiting = false;
        }
    }

    /**
     * Marca rover como desconectado.
     */
    public void setDisconnected(int roverId) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.waiting = true;
            r.lastTelemetry = null; // opcional
        }
    }

    /**
     * Verifica se rover tem uma capacidade.
     */
    public boolean hasCapability(RoverInfo rover, RoverCapability cap) {
        return rover.capabilities.contains(cap);
    }

    /**
     * Verifica se rover cumpre os requisitos de uma missão.
     */
    public boolean meetsRequirements(RoverInfo rover, MissionTask task) {
        for (MissionRequirements req : MissionRequirements.ALL) {
            if (req.task == task) {
                for (RoverCapability cap : req.requiredCaps) {
                    if (!rover.capabilities.contains(cap)) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Informação sobre cada rover.
     */
    public static class RoverInfo {
        public int id;
        public List<RoverCapability> capabilities;
        public InetSocketAddress addr;
        public boolean waiting;
        public boolean registered;
        public int lastSeqFromRover;
        public int lastSeqSent;

        // última telemetria recebida
        public TelemetryPayload lastTelemetry;
    }
}
