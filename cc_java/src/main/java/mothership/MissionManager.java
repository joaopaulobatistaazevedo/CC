package mothership;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
    private final Map<Integer, MissionInfo> missions = new ConcurrentHashMap<>();

    public MissionManager(RoverManager roverManager) {
        this.roverManager = roverManager;
        initDefaultMissions();
    }

    public void registerMission(MissionInfo mission) {
        missions.put(mission.payload.missionId, mission);
    }

    public MissionInfo findMissionByRover(int roverId) {
        for (MissionInfo m : missions.values()) {
            if (m.roverId == roverId && 
                (m.status == MissionStatus.ASSIGNED || m.status == MissionStatus.IN_PROGRESS)) {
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

    public MissionInfo findActiveMissionByRover(int roverId) {
        for (MissionInfo m : missions.values()) {
            if (m.roverId == roverId && 
                (m.status == MissionStatus.ASSIGNED || m.status == MissionStatus.IN_PROGRESS)) {
                return m;
            }
        }
        return null;
    }

    /**
     * Estados possíveis de uma missão
     */
    public enum MissionStatus {
        PENDING,      // Aguardando atribuição
        ASSIGNED,     //   NOVO: Atribuída ao rover (rover a caminho)
        IN_PROGRESS,  // Em execução
        COMPLETED,    // Concluída
        FAILED        // Falhou
    }

    /**
     * Inicializa missões padrão
     */
    private void initDefaultMissions() {
        registerMission(new MissionInfo(new AssignMissionPayload(
                1,
                MissionTask.TASK_CAPTURE_IMAGES, 30, 10,
                new Coord(50, 30), new CaptureParams(5, 1080), 1)));

        registerMission(new MissionInfo(new AssignMissionPayload(
                2,
                MissionTask.TASK_MAP_ZONE, 40, 10,
                new Area(new Coord(100, 50), new Coord(120, 70)), null, 2)));

        registerMission(new MissionInfo(new AssignMissionPayload(
                3,
                MissionTask.TASK_COLLECT_SAMPLE, 20, 10,
                new Coord(75, 25), new SampleParams(3, 10.0f), 3)));

        registerMission(new MissionInfo(new AssignMissionPayload(
                4,
                MissionTask.TASK_MAP_ZONE, 30, 5,
                new Area(new Coord(130, 60), new Coord(160, 90)), null, 0)));

        registerMission(new MissionInfo(new AssignMissionPayload(
                5,
                MissionTask.TASK_CAPTURE_IMAGES, 10, 3,
                new Coord(95, 45), new CaptureParams(3, 720), 1)));

        System.out.println("[MissionManager] " + missions.size() + " missões inicializadas");
    }

    /**
     * Atribui missão a um rover
     */
    public boolean assignMissionToRover(ProtocolContext protocol, RoverInfo rover) throws IOException {
        if (!rover.registered) {
            System.out.println("[DEBUG] Rover não registado, mas inicializado por TCP.");
            return false;
        }
        if (!rover.waiting) {
            System.out.println("[DEBUG] Rover " + rover.id + " não está waiting (waiting=" + rover.waiting + ")");
            return false;
        }

        for (MissionInfo mission : missions.values()) {
            if (mission.status != MissionStatus.PENDING) {
                System.out.println("[DEBUG] Missão " + mission.payload.missionId + " ignorada (status=" + mission.status + ")");
                continue;
            }

            AssignMissionPayload payload = mission.payload;
            if (!roverManager.meetsRequirements(rover, payload.task)) {
                System.out.println("[DEBUG] Rover " + rover.id + " não cumpre requisitos para missão " + mission.payload.missionId + " (task=" + payload.task + ")");
                continue;
            }

            rover.lastSeqSent++;
            int seq = rover.lastSeqSent;

            Message<AssignMissionPayload> msg = new Message<>(
                    MessageType.MSG_ASSIGN_MISSION,
                    rover.id,
                    seq,
                    payload);

            System.out.println("[DEBUG] Tentando atribuir missão " + mission.payload.missionId + " ao rover " + rover.id + "...");

            if (protocol.reliableSend(msg, rover.addr, true)) {
                System.out.println("[Nave-Mãe] Missão " + mission.payload.missionId +
                        " atribuída ao Rover " + rover.id +
                        " (task " + payload.task + ", prioridade " + payload.priority + ")");
                mission.assignTo(rover.id);  //   Agora coloca status = ASSIGNED
                rover.waiting = false;
                System.out.println("[DEBUG] Rover " + rover.id + " -> waiting = false");
                return true;
            } else {
                System.out.println("[Nave-Mãe] ERRO: Falha ao atribuir missão " +
                        mission.payload.missionId + " ao Rover " + rover.id);
                return false;
            }
        }

        System.out.println("[Nave-Mãe] Nenhuma missão compatível disponível para Rover " + rover.id);
        return false;
    }

    /**
     *   NOVO: Marca missão como iniciada (quando rover chega ao local e começa a executar)
     */
    public synchronized void startMission(int missionId) {
        MissionInfo mission = missions.get(missionId);
        if (mission != null && mission.status == MissionStatus.ASSIGNED) {
            mission.status = MissionStatus.IN_PROGRESS;
            mission.startTime = System.currentTimeMillis();
            System.out.println("[DEBUG] Missão " + missionId + " -> status: ASSIGNED → IN_PROGRESS");
            System.out.println("[Nave-Mãe] Rover " + mission.roverId + " iniciou execução da missão " + missionId);
        }
    }

    /**
     * Atualiza o progresso de uma missão
     */
    public synchronized void updateMissionProgress(int missionId, int progress, String summary) {
        MissionInfo mission = missions.get(missionId);

        if (mission != null) {
            //   Se está a enviar progresso pela primeira vez, marcar como IN_PROGRESS
            if (mission.status == MissionStatus.ASSIGNED) {
                mission.status = MissionStatus.IN_PROGRESS;
                mission.startTime = System.currentTimeMillis();
                System.out.println("[DEBUG] Missão " + missionId + " -> status: ASSIGNED → IN_PROGRESS (primeiro progresso)");
            }

            System.out.println("[DEBUG] updateMissionProgress chamado: roverId=" + mission.roverId + ", progress=" + progress + "%");
            System.out.println("[DEBUG] Missão " + mission.payload.missionId + " encontrada (status=" + mission.status + ", assigned=" + mission.assigned + ")");
            mission.updateProgress(progress, summary);
            System.out.println("[Nave-Mãe] Progresso da missão " + mission.payload.missionId + ": " + progress + "%");
        } else {
            System.out.println("[DEBUG] ERRO: Nenhuma missão encontrada com id=" + missionId);
        }
    }

    /**
     * Estrutura da missão (dados + estado)
     */
    public static class MissionInfo {
        public final AssignMissionPayload payload;

        // Estado dinâmico
        public boolean assigned = false;
        public int roverId = -1;
        public MissionStatus status = MissionStatus.PENDING;
        public int progress = 0;
        public String currentSummary = "";
        public long startTime = 0;
        public long endTime = 0;
        public long lastUpdate = 0;

        public MissionInfo(AssignMissionPayload payload) {
            this.payload = payload;
        }

        public synchronized void assignTo(int roverId) {
            this.roverId = roverId;
            this.assigned = true;
            this.status = MissionStatus.ASSIGNED;  //   ASSIGNED em vez de IN_PROGRESS
            this.progress = 0;
            this.currentSummary = "";
            System.out.println("[DEBUG] Missão " + payload.missionId + " -> assignTo rover " + roverId + ", status = ASSIGNED");
        }

        public synchronized void updateProgress(int progress, String summary) {
            int oldProgress = this.progress;
            MissionStatus oldStatus = this.status;

            this.progress = progress;
            this.currentSummary = summary != null ? summary : "";
            this.lastUpdate = System.currentTimeMillis();

            System.out.println("[DEBUG] Missão " + payload.missionId + " -> progress: " + oldProgress + "% → " + progress + "%");

            if (progress >= 100 && this.status == MissionStatus.IN_PROGRESS) {
                this.status = MissionStatus.COMPLETED;
                this.endTime = System.currentTimeMillis();
                long duration = (endTime - startTime) / 1000;
                System.out.println("[DEBUG] Missão " + payload.missionId + " -> status: " + oldStatus + " → COMPLETED (duração: " + duration + "s)");
                System.out.println("[DEBUG] Missão " + payload.missionId + " -> rover " + this.roverId + " libertado");
            }
        }

        public synchronized void updateProgress(int progress) {
            updateProgress(progress, "");
        }
    }
}