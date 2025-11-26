package mothership;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import common.Config;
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
 * Gestor de missões (Thread-Safe)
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
            if (m.getRoverId() == roverId && m.isActive()) {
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
        return findMissionByRover(roverId);
    }

    public enum MissionStatus {
        PENDING,
        ASSIGNED,
        IN_PROGRESS,
        COMPLETED,
        FAILED
    }

    private void initDefaultMissions() {
        registerMission(new MissionInfo(new AssignMissionPayload(
                Config.MISSION_1_ID,
                MissionTask.TASK_CAPTURE_IMAGES,
                Config.MISSION_1_DURATION,
                Config.MISSION_1_UPDATE_INTERVAL,
                new Coord(Config.MISSION_1_COORD_X, Config.MISSION_1_COORD_Y),
                new CaptureParams(Config.MISSION_1_PHOTO_COUNT, Config.MISSION_1_RESOLUTION),
                Config.MISSION_1_PRIORITY
        )));

        registerMission(new MissionInfo(new AssignMissionPayload(
                Config.MISSION_2_ID,
                MissionTask.TASK_MAP_ZONE,
                Config.MISSION_2_DURATION,
                Config.MISSION_2_UPDATE_INTERVAL,
                new Area(
                        new Coord(Config.MISSION_2_AREA_X1, Config.MISSION_2_AREA_Y1),
                        new Coord(Config.MISSION_2_AREA_X2, Config.MISSION_2_AREA_Y2)
                ),
                null,
                Config.MISSION_2_PRIORITY
        )));

        registerMission(new MissionInfo(new AssignMissionPayload(
                Config.MISSION_3_ID,
                MissionTask.TASK_COLLECT_SAMPLE,
                Config.MISSION_3_DURATION,
                Config.MISSION_3_UPDATE_INTERVAL,
                new Coord(Config.MISSION_3_COORD_X, Config.MISSION_3_COORD_Y),
                new SampleParams(Config.MISSION_3_SAMPLE_COUNT, Config.MISSION_3_SAMPLE_DEPTH),
                Config.MISSION_3_PRIORITY
        )));

        registerMission(new MissionInfo(new AssignMissionPayload(
                Config.MISSION_4_ID,
                MissionTask.TASK_MAP_ZONE,
                Config.MISSION_4_DURATION,
                Config.MISSION_4_UPDATE_INTERVAL,
                new Area(
                        new Coord(Config.MISSION_4_AREA_X1, Config.MISSION_4_AREA_Y1),
                        new Coord(Config.MISSION_4_AREA_X2, Config.MISSION_4_AREA_Y2)
                ),
                null,
                Config.MISSION_4_PRIORITY
        )));

        registerMission(new MissionInfo(new AssignMissionPayload(
                Config.MISSION_5_ID,
                MissionTask.TASK_CAPTURE_IMAGES,
                Config.MISSION_5_DURATION,
                Config.MISSION_5_UPDATE_INTERVAL,
                new Coord(Config.MISSION_5_COORD_X, Config.MISSION_5_COORD_Y),
                new CaptureParams(Config.MISSION_5_PHOTO_COUNT, Config.MISSION_5_RESOLUTION),
                Config.MISSION_5_PRIORITY
        )));

        System.out.println("[MissionManager] " + Config.DEFAULT_MISSIONS_COUNT + " missões inicializadas");
    }

    public boolean assignMissionToRover(ProtocolContext protocol, RoverInfo rover) throws IOException {
        if (!rover.isRegistered()) {
            System.out.println("[DEBUG] Rover não registado");
            return false;
        }

        if (!rover.tryAssignMission()) {
            System.out.println("[DEBUG] Rover " + rover.id + " não está waiting");
            return false;
        }

        for (MissionInfo mission : missions.values()) {
            if (!mission.tryAssign()) {
                continue;
            }

            AssignMissionPayload payload = mission.payload;
            if (!roverManager.meetsRequirements(rover, payload.task)) {
                mission.unassign();
                System.out.println("[DEBUG] Rover " + rover.id + " não cumpre requisitos");
                continue;
            }

            int seq = rover.incrementLastSeqSent();

            Message<AssignMissionPayload> msg = new Message<>(
                    MessageType.MSG_ASSIGN_MISSION,
                    rover.id,
                    seq,
                    payload);

            System.out.println("[DEBUG] Tentando atribuir missão " + mission.payload.missionId +
                    " ao rover " + rover.id + "...");

            if (protocol.reliableSend(msg, rover.getAddress(), true)) {
                System.out.println("[Nave-Mãe] Missão " + mission.payload.missionId +
                        " atribuída ao Rover " + rover.id +
                        " (task " + payload.task + ", prioridade " + payload.priority + ")");
                mission.assignTo(rover.id);
                return true;
            } else {
                System.out.println("[Nave-Mãe] ERRO: Falha ao atribuir missão " +
                        mission.payload.missionId + " ao Rover " + rover.id);
                mission.unassign();
                rover.rollbackAssignment();
                return false;
            }
        }

        rover.rollbackAssignment(); 
        System.out.println("[Nave-Mãe] Nenhuma missão compatível disponível para Rover " + rover.id);
        return false;
    }

    public void startMission(int missionId) {
        MissionInfo mission = missions.get(missionId);
        if (mission != null) {
            mission.start();
        }
    }

    public void updateMissionProgress(int missionId, int progress, String summary) {
        MissionInfo mission = missions.get(missionId);

        if (mission != null) {
            mission.updateProgress(progress, summary);
            System.out.println("[Nave-Mãe] Progresso da missão " + mission.payload.missionId + ": " + progress + "%");
        } else {
            System.out.println("[DEBUG] ERRO: Nenhuma missão encontrada com id=" + missionId);
        }
    }

    /**
     * Thread-safe MissionInfo usando lock-free onde possível
     */
    public static class MissionInfo {
        public final AssignMissionPayload payload;

        private final AtomicReference<MissionStatus> status;
        private final AtomicInteger roverId;
        private final AtomicInteger progress;
        private final AtomicReference<String> currentSummary;
        private final AtomicLong startTime;
        private final AtomicLong endTime;
        private final AtomicLong lastUpdate;
        private volatile boolean assigned;

        public MissionInfo(AssignMissionPayload payload) {
            this.payload = payload;
            this.status = new AtomicReference<>(MissionStatus.PENDING);
            this.roverId = new AtomicInteger(-1);
            this.progress = new AtomicInteger(0);
            this.currentSummary = new AtomicReference<>("");
            this.startTime = new AtomicLong(0);
            this.endTime = new AtomicLong(0);
            this.lastUpdate = new AtomicLong(0);
            this.assigned = false;
        }

        public boolean tryAssign() {
            MissionStatus current = status.get();
            if (current == MissionStatus.PENDING) {
                return status.compareAndSet(MissionStatus.PENDING, MissionStatus.ASSIGNED);
            }
            return false;
        }

        public void unassign() {
            status.compareAndSet(MissionStatus.ASSIGNED, MissionStatus.PENDING);
            assigned = false;
        }

        public synchronized void assignTo(int roverId) {
            this.roverId.set(roverId);
            this.progress.set(0);
            this.currentSummary.set("");
            this.assigned = true;  
        }
        
        public synchronized boolean isAssigned() {
            return assigned;
        }

        public void start() {
            if (status.compareAndSet(MissionStatus.ASSIGNED, MissionStatus.IN_PROGRESS)) {
                startTime.set(System.currentTimeMillis());
                System.out.println("[DEBUG] Missão " + payload.missionId + " -> status: ASSIGNED → IN_PROGRESS");
                System.out.println("[Nave-Mãe] Rover " + roverId.get() + " iniciou execução da missão " + payload.missionId);
            }
        }

        public void updateProgress(int newProgress, String summary) {
            int oldProgress = progress.getAndSet(newProgress);
            currentSummary.set(summary != null ? summary : "");
            lastUpdate.set(System.currentTimeMillis());

            // Auto-start se necessário
            if (status.compareAndSet(MissionStatus.ASSIGNED, MissionStatus.IN_PROGRESS)) {
                startTime.set(System.currentTimeMillis());
                System.out.println("[DEBUG] Missão " + payload.missionId +
                        " -> status: ASSIGNED → IN_PROGRESS (primeiro progresso)");
            }

            System.out.println("[DEBUG] Missão " + payload.missionId + " -> progress: " +
                    oldProgress + "% → " + newProgress + "%");

            if (newProgress >= 100 && status.compareAndSet(MissionStatus.IN_PROGRESS, MissionStatus.COMPLETED)) {
                long end = System.currentTimeMillis();
                endTime.set(end);
                long duration = (end - startTime.get()) / 1000;
                System.out.println("[DEBUG] Missão " + payload.missionId + " -> status: IN_PROGRESS → COMPLETED (duração: " + duration + "s)");
                System.out.println("[DEBUG] Missão " + payload.missionId + " -> rover " +
                        this.roverId.get() + " libertado");
            }
        }

        // Getters thread-safe
        public int getRoverId() {
            return roverId.get();
        }

        public MissionStatus getStatus() {
            return status.get();
        }

        public int getProgress() {
            return progress.get();
        }

        public String getCurrentSummary() {
            return currentSummary.get();
        }

        public long getStartTime() {
            return startTime.get();
        }

        public long getEndTime() {
            return endTime.get();
        }

        public long getLastUpdate() {
            return lastUpdate.get();
        }

        

        public boolean isActive() {
            MissionStatus s = status.get();
            return s == MissionStatus.ASSIGNED || s == MissionStatus.IN_PROGRESS;
        }
    }
}