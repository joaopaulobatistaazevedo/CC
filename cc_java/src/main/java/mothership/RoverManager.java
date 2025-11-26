package mothership;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import common.Config;
import common.MessageFormat.MissionTask;
import common.MessageFormat.RoverCapability;
import common.payloads.TelemetryPayload;

/**
 * Gestor de rovers registados e respetivo estado atual.
 * Thread-safe com lock-free operations onde possível.
 */
public class RoverManager {

    private final Map<Integer, RoverInfo> rovers;

    public RoverManager() {
        this.rovers = new ConcurrentHashMap<>();
    }

    public RoverInfo findRover(int roverId) {
        RoverInfo r = rovers.get(roverId);
        return (r != null && r.isRegistered()) ? r : null;
    }

    public List<RoverInfo> getAllRovers() {
        return List.copyOf(rovers.values());
    }




    /**
     * Regista rover temporariamente (só com ID e endereço)
     * Usado quando telemetria chega ANTES do registo UDP
     */
    public void registerRoverTemporary(int roverId, InetSocketAddress addr) {
        RoverInfo existing = rovers.get(roverId);

        if (existing != null) {
            // Rover já existe, apenas atualizar endereço
            existing.setAddress(addr);
            return;
        }

        // Criar rover temporário (sem capacidades, sem marcar como registered)
        RoverInfo rover = new RoverInfo(roverId);
        rover.setAddress(addr);
        // NÃO chamar rover.setRegistered(true)
        // NÃO chamar rover.setWaiting(true)

        rovers.put(roverId, rover);

        System.out.println("[RoverManager] Rover " + roverId + 
            " registado temporariamente (aguardando registo UDP com capacidades)");
    }

    public void registerRover(int roverId, List<RoverCapability> caps, InetSocketAddress addr) {
        
        RoverInfo existing = rovers.get(roverId);
    
        if (existing != null) {
            if (caps != null && !caps.isEmpty()) {
                existing.setCapabilities(List.copyOf(caps));
            }
            if (addr != null) {
                existing.setAddress(addr);
            }
            existing.setRegistered(true);
            existing.setWaiting(true);
        return;
        }
        
        if (rovers.size() >= Config.MAX_ROVERS) {
            System.out.println("[Nave-Mãe] Limite de rovers atingido");
            return;
        }

        RoverInfo rover = new RoverInfo(roverId);
        
        if (caps != null) {
            rover.setCapabilities(List.copyOf(caps));
            rover.setAddress(addr);
            rover.setRegistered(true);
            rover.setWaiting(true);
        }

        rovers.put(roverId, rover);
        System.out.println("[Nave-Mãe] Rover " + roverId + " registado com capacidades");
    }

    public void updateTelemetry(int roverId, TelemetryPayload payload) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.setLastTelemetry(payload);
        }
    }

    public void setConnected(int roverId, InetSocketAddress addr) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.setAddress(addr);
            r.setWaiting(false);
        }
    }

    public void setDisconnected(int roverId) {
        RoverInfo r = findRover(roverId);
        if (r != null) {
            r.setWaiting(true);
            r.setLastTelemetry(null);
        }
    }

    public boolean hasCapability(RoverInfo rover, RoverCapability cap) {
        return rover.getCapabilities().contains(cap);
    }

    public boolean meetsRequirements(RoverInfo rover, MissionTask task) {
        for (MissionRequirements req : MissionRequirements.ALL) {
            if (req.task == task) {
                List<RoverCapability> roverCaps = rover.getCapabilities();
                for (RoverCapability cap : req.requiredCaps) {
                    if (!roverCaps.contains(cap)) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Thread-safe RoverInfo usando lock-free operations.
     */
    public static class RoverInfo {
        public final int id;
        
        // Atomic references para dados que mudam
        private final AtomicReference<List<RoverCapability>> capabilities;
        private final AtomicReference<InetSocketAddress> addr;
        private final AtomicReference<TelemetryPayload> lastTelemetry;
        
        // Volatile para flags booleanas (leitura/escrita atómica)
        private volatile boolean waiting;
        private volatile boolean registered;
        
        // AtomicInteger para contadores (operações compostas thread-safe)
        private final AtomicInteger lastSeqFromRover;
        private final AtomicInteger lastSeqSent;

        public RoverInfo(int id) {
            this.id = id;
            this.capabilities = new AtomicReference<>(List.of());
            this.addr = new AtomicReference<>();
            this.lastTelemetry = new AtomicReference<>();
            this.lastSeqFromRover = new AtomicInteger(0);
            this.lastSeqSent = new AtomicInteger(0);
            this.waiting = false;
            this.registered = false;
        }

        // Getters thread-safe
        public List<RoverCapability> getCapabilities() {
            return capabilities.get();
        }

        public InetSocketAddress getAddress() {
            return addr.get();
        }

        public TelemetryPayload getLastTelemetry() {
            return lastTelemetry.get();
        }

        public boolean isWaiting() {
            return waiting;
        }

        public boolean isRegistered() {
            return registered;
        }

        public int getLastSeqFromRover() {
            return lastSeqFromRover.get();
        }

        public int getLastSeqSent() {
            return lastSeqSent.get();
        }
        

        // Setters thread-safe
        public void setCapabilities(List<RoverCapability> caps) {
            capabilities.set(caps);
        }

        public void setAddress(InetSocketAddress address) {
            addr.set(address);
        }

        public void setLastTelemetry(TelemetryPayload telemetry) {
            lastTelemetry.set(telemetry);
        }

        public void setWaiting(boolean value) {
            waiting = value;
        }

        public void setRegistered(boolean value) {
            registered = value;
        }

        // Operações atómicas para sequências
        public int incrementLastSeqSent() {
            return lastSeqSent.incrementAndGet();
        }

        public void setLastSeqFromRover(int seq) {
            lastSeqFromRover.set(seq);
        }

        public boolean updateLastSeqFromRoverIfGreater(int newSeq) {
            while (true) {
                int current = lastSeqFromRover.get();
                
                // Se newSeq não é maior que current, é duplicada/antiga
                if (newSeq <= current) {
                    return false;
                }
                
                // Tentar atualizar atomicamente
                if (lastSeqFromRover.compareAndSet(current, newSeq)) {
                    return true;  // Atualizou com sucesso
                }
                
                // Outro thread atualizou, tentar novamente
            }
        }

        // Operação composta thread-safe
        public synchronized boolean tryAssignMission() {
            if (waiting && registered) {
                waiting = false;
                return true;
            }
            return false;
        }
        
        // Adicionar método para rollback:
        public synchronized void rollbackAssignment() {
            if (registered) {
                waiting = true;
            }
            System.out.println("[DEBUG] Rover " + id + " rollback -> waiting=true");
        }

        public synchronized void markReadyForMission() {
            if (registered) {
                waiting = true;
            }
        }
    }
}