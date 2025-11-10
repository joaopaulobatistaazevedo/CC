package mothership;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import common.MessageFormat.Message;
import common.MessageFormat.MessageType;
import common.MessageFormat.MissionTask;
import common.locations.Area;
import common.locations.Coord;
import common.parameters.CaptureParams;
import common.parameters.SampleParams;
import common.payloads.AssignMissionPayload;
import mothership.RoverManager.RoverInfo;
import protocol.ProtocolContext;

/**
 * Gestor de missões
 */
public class MissionManager {

    private final RoverManager roverManager;
    private final Map<Integer, MissionInfo> missions = new HashMap<>();

    public MissionManager(RoverManager roverManager) {
        this.roverManager = roverManager;
        initDefaultMissions();
    }

    public void registerMission(MissionInfo mission) {
        missions.put(mission.id, mission);
    }

    public MissionInfo findMissionByRover(int roverId) {
        for (MissionInfo m : missions.values()) {
            if (m.roverId == roverId) {
                return m;
            }
        }
        return null;
    }

    public MissionInfo findMissionById(int id) {
        return missions.get(id);
    }

    public List<MissionInfo> getAllMissions() {
    return new ArrayList<>(missions.values());
}


    /**
     * Estados possíveis de uma missão
     */
    public enum MissionStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }
    
    /**
     * Estrutura da missão (dados + estado)
     */
    public static class MissionInfo {
        public final int id;
        public final AssignMissionPayload payload;

        // Estado dinâmico
        public boolean assigned = false;
        public int roverId = -1;
        public MissionStatus status = MissionStatus.PENDING;
        public int progress = 0;
        public long startTime = 0;
        public long endTime = 0;
        public long lastUpdate = 0;

        public MissionInfo(int id, AssignMissionPayload payload) {
            this.id = id;
            this.payload = payload;
        }

        public void assignTo(int roverId) {
            this.roverId = roverId;
            this.assigned = true;
            this.status = MissionStatus.IN_PROGRESS;
            this.startTime = System.currentTimeMillis();
        }

        public void updateProgress(int progress) {
            this.progress = progress;
            this.lastUpdate = System.currentTimeMillis();
            if (progress >= 100) {
                this.status = MissionStatus.COMPLETED;
                this.endTime = System.currentTimeMillis();
            }
        }
    }

    /**
     * Inicializa missões padrão
     */
    private void initDefaultMissions() {
        registerMission(new MissionInfo(1, new AssignMissionPayload(
                MissionTask.TASK_CAPTURE_IMAGES, 30, 10,
                new Coord(50, 30), new CaptureParams(5, 1080), 1)));

        registerMission(new MissionInfo(2, new AssignMissionPayload(
                MissionTask.TASK_MAP_ZONE, 40, 10,
                new Area(new Coord(100, 50), new Coord(120, 70)), null, 2)));

        registerMission(new MissionInfo(3, new AssignMissionPayload(
                MissionTask.TASK_COLLECT_SAMPLE, 20, 10,
                new Coord(75, 25), new SampleParams(3, 10.0f), 3)));

        registerMission(new MissionInfo(4, new AssignMissionPayload(
                MissionTask.TASK_MAP_ZONE, 30, 5,
                new Area(new Coord(130, 60), new Coord(160, 90)), null, 0)));

        registerMission(new MissionInfo(5, new AssignMissionPayload(
                MissionTask.TASK_CAPTURE_IMAGES, 10, 3,
                new Coord(95, 45), new CaptureParams(3, 720), 1)));
    }

    /**
     * Atribui missão a um rover
     */
    public boolean assignMissionToRover(ProtocolContext protocol, RoverInfo rover) throws IOException {
        if (!rover.waiting)
            return false;

        for (MissionInfo mission : missions.values()) {
            if (mission.assigned)
                continue;

            AssignMissionPayload payload = mission.payload;
            if (!roverManager.meetsRequirements(rover, payload.task))
                continue;

            rover.lastSeqSent++;
            int seq = rover.lastSeqSent;

            Message<AssignMissionPayload> msg = new Message<>(
                    MessageType.MSG_ASSIGN_MISSION,
                    rover.id,
                    seq,
                    payload);

            if (protocol.reliableSend(msg, rover.addr, true)) {
                System.out.println("[Nave-Mãe] Missão " + mission.id +
                        " atribuída ao Rover " + rover.id +
                        " (task " + payload.task + ", prioridade " + payload.priority + ")");
                mission.assignTo(rover.id);
                rover.waiting = false;
                return true;
            } else {
                System.out.println("[Nave-Mãe] ERRO: Falha ao atribuir missão " +
                        mission.id + " ao Rover " + rover.id);
                return false;
            }
        }

        System.out.println("[Nave-Mãe] Nenhuma missão compatível disponível para Rover " + rover.id);
        return false;
    }

    /**
     * Atualiza o progresso de uma missão (ex: ao receber update do rover)
     */
    public void updateMissionProgress(int roverId, int progress) {
        for (MissionInfo mission : missions.values()) {
            if (mission.roverId == roverId && mission.status == MissionStatus.IN_PROGRESS) {
                mission.updateProgress(progress);
                System.out.println("[Nave-Mãe] Progresso da missão " + mission.id + ": " + progress + "%");
                break;
            }
        }
    }

}
