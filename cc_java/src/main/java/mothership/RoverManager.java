package mothership;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.MissionTask;
import common.MessageFormat.RoverCapability;

/**
 * Gestor de rovers registados
 */
public class RoverManager {

    private static final int MAX_ROVERS = 10;
    private final List<RoverInfo> rovers;

    public RoverManager() {
        rovers = new ArrayList<>();
    }

    /**
     * Encontra rover por ID
     */
    public RoverInfo findRover(int roverId) {
        for (RoverInfo rover : rovers) {
            if (rover.id == roverId && rover.registered) {
                return rover;
            }
        }
        return null;
    }

    public List<RoverInfo> getAllRovers() {
        return new ArrayList<>(rovers); // devolve uma cópia para não expor a lista interna
    }
    


    /**
     * Regista um novo rover
     */
    public void registerRover(int roverId, List<RoverCapability> caps, InetSocketAddress addr) {
        if (rovers.size() >= MAX_ROVERS) {
            System.out.println("[Nave-Mãe] Limite de rovers atingido");
            return;
        }

        RoverInfo rover = new RoverInfo();
        rover.id = roverId;
        rover.capabilities = new ArrayList<>(caps); // copia da lista passada
        rover.addr = addr;
        rover.registered = true;
        rover.waiting = true;
        rover.lastSeqFromRover= 0;
        rover.lastSeqSent = 0;
        
        rovers.add(rover);

        System.out.println("[Nave-Mãe] Rover " + roverId + " registado com " +
                rover.capabilities.size() + " capacidades");
    }

    /**
     * Verifica se rover tem capacidade específica
     */
    public boolean hasCapability(RoverInfo rover, RoverCapability cap) {
        return rover.capabilities.contains(cap);
    }

    /**
     * Verifica se rover cumpre requisitos de uma missão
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
     * Informação sobre cada rover
     */
    public static class RoverInfo {
        public int id;
        public List<RoverCapability> capabilities;
        public InetSocketAddress addr;
        public boolean waiting;
        public boolean registered;
        public int lastSeqFromRover;
        public int lastSeqSent;

    }
}