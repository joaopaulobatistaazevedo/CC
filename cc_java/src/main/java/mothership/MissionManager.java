package mothership;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import common.Config;
import common.message.Message;
import common.message.MessageType;
import common.message.MissionTask;
import common.locations.Area;
import common.locations.Coord;
import common.parameters.CaptureParams;
import common.parameters.SampleParams;
import common.payloads.AssignMissionPayload;
import mothership.RoverManager.RoverInfo;
import protocol.ProtocolContext;

/**
 * Gestor de missões da Nave-Mãe
 */
public class MissionManager {

    private final RoverManager roverManager;
    private final Map<Integer, MissionInfo> missions = new ConcurrentHashMap<>();
    
    // Timeout para missões sem updates (15 segundos)
    private static final long STALE_MISSION_TIMEOUT_MS = 15 * 1000;

    public MissionManager(RoverManager roverManager) {
        this.roverManager = roverManager;
        initDefaultMissions();
        startStaleMissionChecker();
    }

    /**
     * Thread que verifica missões "presas" periodicamente
     */
    private void startStaleMissionChecker() {
        Thread checker = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(5000);  // Verificar a cada 5 segundos
                    checkStaleMissions();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "StaleMissionChecker");
        checker.setDaemon(true);
        checker.start();
    }

    /**
     * Verifica missões que estão IN_PROGRESS há muito tempo sem updates
     */
    public void checkStaleMissions() {
        long now = System.currentTimeMillis();
        
        for (MissionInfo mission : missions.values()) {
            if (mission.getStatus() == MissionStatus.IN_PROGRESS) {
                long lastUpdate = mission.getLastUpdate();
                long startTime = mission.getStartTime();
                
                // Se nunca teve update, usar startTime
                long referenceTime = lastUpdate > 0 ? lastUpdate : startTime;
                
                if (referenceTime > 0 && (now - referenceTime) > STALE_MISSION_TIMEOUT_MS) {
                    System.out.println("[Nave-Mãe] ⚠️ Missão " + mission.payload.missionId + 
                                     " sem updates há muito tempo - marcando como FAILED");
                    mission.markFailed();
                    
                    // Libertar o rover
                    RoverInfo rover = roverManager.findRover(mission.getRoverId());
                    if (rover != null) {
                        rover.markReadyForMission();
                        System.out.println("[Nave-Mãe] Rover " + rover.id + " libertado");
                    }
                }
            }
        }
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
        PENDING(1),
        ASSIGNED(2),
        IN_PROGRESS(3),
        COMPLETED(4),
        FAILED(5);

        private final int code;

        MissionStatus(int code) {
            this.code = code;
        }

        public int getCode() {
            return code;
        }

        public static MissionStatus fromCode(int code) {
            for (MissionStatus cap : values()) {
                if (cap.code == code) {
                    return cap;
                }
            }
            throw new IllegalArgumentException("Código de RoverCapability inválido: " + code);
        }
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

    /**
     * Atribui missão ao rover respeitando prioridades.
     * Prioridade maior é mais urgente.
     */
    public boolean assignMissionToRover(ProtocolContext protocol, RoverInfo rover) throws IOException {
        if (!rover.isRegistered()) {
            System.out.println("[DEBUG] Rover não registado");
            return false;
        }

        if (!rover.tryAssignMission()) {
            System.out.println("[DEBUG] Rover " + rover.id + " não está waiting");
            return false;
        }

        // Ordenar missões por prioridade
        List<MissionInfo> sortedMissions = missions.values().stream()
            .sorted(Comparator.comparingInt((MissionInfo m) -> m.payload.priority).reversed())
            .collect(Collectors.toList());

        System.out.println("[DEBUG] Procurando missão para Rover " + rover.id + " (ordem de prioridade):");
        for (MissionInfo m : sortedMissions) {
            if (m.getStatus() == MissionStatus.PENDING) {
                System.out.println("  - Missão " + m.payload.missionId + 
                                 " (prioridade " + m.payload.priority + 
                                 ", status: " + m.getStatus() + ")");
            }
        }

        for (MissionInfo mission : sortedMissions) {
            if (!mission.tryAssign()) {
                continue;
            }

            AssignMissionPayload payload = mission.payload;
            if (!roverManager.meetsRequirements(rover, payload.task)) {
                mission.unassign();
                System.out.println("[Nave-Mãe] Rover " + rover.id + " não cumpre requisitos para missão " + 
                                 mission.payload.missionId);
                continue;
            }

            int seq = rover.incrementLastSeqSent();

            Message<AssignMissionPayload> msg = new Message<>(
                    MessageType.MSG_ASSIGN_MISSION,
                    rover.id,
                    seq,
                    payload);

            System.out.println("[Nave-Mãe] 🎯 Atribuindo missão " + mission.payload.missionId +
                    " (PRIORIDADE " + payload.priority + ") ao Rover " + rover.id);

            if (protocol.reliableSend(msg, rover.getAddress(), true)) {
                System.out.println("[Nave-Mãe] Missão " + mission.payload.missionId +
                        " atribuída ao Rover " + rover.id +
                        " (task " + payload.task + ", prioridade " + payload.priority + ")");
                mission.assignTo(rover.id);
                return true;
            } else {
                System.out.println("[Nave-Mãe] Falha ao atribuir missão " +
                        mission.payload.missionId + " ao Rover " + rover.id);
                mission.unassign();
                rover.rollbackAssignment();
                
                // Agendar retry após alguns segundos
                final int roverId = rover.id;
                final ProtocolContext proto = protocol;
                new Thread(() -> {
                    try {
                        System.out.println("[Nave-Mãe] Tentando novamente em 5 segundos...");
                        Thread.sleep(5000);
                        RoverInfo roverRetry = roverManager.findRover(roverId);
                        if (roverRetry != null && roverRetry.isWaiting()) {
                            assignMissionToRover(proto, roverRetry);
                        }
                    } catch (Exception e) {
                        System.err.println("[Nave-Mãe] Erro no retry: " + e.getMessage());
                    }
                }, "AssignRetry-" + roverId).start();
                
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
     * Informações sobre uma missão atribuída, com progresso e sumário atuais.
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
            }
        }

        public void updateProgress(int newProgress, String summary) {
            int oldProgress = progress.getAndSet(newProgress);
            currentSummary.set(summary != null ? summary : "");
            lastUpdate.set(System.currentTimeMillis());

            if (status.compareAndSet(MissionStatus.ASSIGNED, MissionStatus.IN_PROGRESS)) {
                startTime.set(System.currentTimeMillis());
                System.out.println("[DEBUG] Missão " + payload.missionId +
                        " -> status: ASSIGNED → IN_PROGRESS (primeiro progresso)");
            }

            System.out.println("[DEBUG] Missão " + payload.missionId + " -> progress: " +
                    oldProgress + "% → " + newProgress + "%");

            // Completar missão se progresso = 100%
            if (newProgress >= 100) {
                MissionStatus currentStatus = status.get();
                if (currentStatus == MissionStatus.IN_PROGRESS || 
                    currentStatus == MissionStatus.ASSIGNED) {
                    if (status.compareAndSet(currentStatus, MissionStatus.COMPLETED)) {
                        long end = System.currentTimeMillis();
                        endTime.set(end);
                        roverId.set(-1);  // Libertar rover
                        assigned = false;
                        long duration = (end - startTime.get()) / 1000;
                        System.out.println("[DEBUG] Missão " + payload.missionId + 
                                          " → status: " + currentStatus + " → COMPLETED (duração: " + 
                                          duration + "s, rover libertado)");
                    }
                }
            }
        }
        
        /**
         * Marca missão como falhada (timeout ou erro)
         */
        public void markFailed() {
            MissionStatus current = status.get();
            if (current == MissionStatus.IN_PROGRESS || current == MissionStatus.ASSIGNED) {
                status.set(MissionStatus.FAILED);
                endTime.set(System.currentTimeMillis());
                roverId.set(-1);  // Libertar rover
                assigned = false;
                progress.set(0);
                System.out.println("[DEBUG] Missão " + payload.missionId + 
                                  " → status: " + current + " → FAILED (rover libertado)");
            }
        }

        /**
         * Completa missão e liberta todos os recursos
         */
        public void complete() {
            MissionStatus current = status.get();
            if (current == MissionStatus.IN_PROGRESS || 
                current == MissionStatus.ASSIGNED) {
                
                status.set(MissionStatus.COMPLETED);
                progress.set(100);
                endTime.set(System.currentTimeMillis());
                currentSummary.set("Completada");
                roverId.set(-1);  // Libertar rover
                assigned = false;
                
                System.out.println("[MissionInfo] Missão " + payload.missionId + 
                                  " → COMPLETED (rover libertado)");
            }
        }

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

        public int getId() {
            return payload.missionId;
        }

        public boolean isActive() {
            MissionStatus s = status.get();
            return s == MissionStatus.ASSIGNED || s == MissionStatus.IN_PROGRESS;
        }
    }
}