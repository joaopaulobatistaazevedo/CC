package mothership;

import java.io.IOException;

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

        private static final int TOTAL_MISSIONS = 5;
        private final AssignMissionPayload[] missionPayloads;
        private final boolean[] missionsAssigned;
        private final RoverManager roverManager;
        private final int[] missionRovers;

        public MissionManager(RoverManager roverManager) {
                this.roverManager = roverManager;
                this.missionPayloads = new AssignMissionPayload[TOTAL_MISSIONS];
                this.missionsAssigned = new boolean[TOTAL_MISSIONS];
                this.missionRovers = new int[TOTAL_MISSIONS]; 
                initDefaultMissions();
        }

        /**
         * Inicializa missões padrão
         */
        private void initDefaultMissions() {
                // Missão 1: Captura de Imagens
                missionPayloads[0] = new AssignMissionPayload(
                                MissionTask.TASK_CAPTURE_IMAGES, // enum diretamente
                                30, // durationSeconds
                                10, // updateIntervalSeconds
                                new Coord(50, 30), // location
                                new CaptureParams(5, 1080), // param
                                1 // priority
                );

                // Missão 2: Mapear Zona
                missionPayloads[1] = new AssignMissionPayload(
                                MissionTask.TASK_MAP_ZONE,
                                40,
                                10,
                                new Area(new Coord(100, 50), new Coord(120, 70)), // precisa do construtor
                                null,
                                2);

                // Missão 3: Coletar Amostra
                missionPayloads[2] = new AssignMissionPayload(
                                MissionTask.TASK_COLLECT_SAMPLE,
                                20,
                                10,
                                new Coord(75, 25),
                                new SampleParams(3, 10.0f),
                                3);

                // Missão 4: Mapear Zona 2
                missionPayloads[3] = new AssignMissionPayload(
                                MissionTask.TASK_MAP_ZONE,
                                30,
                                5,
                                new Area(new Coord(130, 60), new Coord(160, 90)),
                                null,
                                0);

                // Missão 5: Captura de Imagens 2
                missionPayloads[4] = new AssignMissionPayload(
                                MissionTask.TASK_CAPTURE_IMAGES,
                                10,
                                3,
                                new Coord(95, 45),
                                new CaptureParams(3, 720),
                                1);
        }

        /**
         * Atribui missão a um rover
         */
        public boolean assignMissionToRover(ProtocolContext protocol, RoverInfo rover)
                        throws IOException {

                if (!rover.waiting) {
                        return false;
                }

                for (int i = 0; i < TOTAL_MISSIONS; i++) {
                        if (missionsAssigned[i]) {
                                continue;
                        }

                        rover.lastSeqSent++;
                        int seq = rover.lastSeqSent;


                        AssignMissionPayload mission = missionPayloads[i];
                        if (!roverManager.meetsRequirements(rover, mission.task)) {
                                continue;
                        }


                        Message<AssignMissionPayload> msg = new Message<>(
                                        MessageType.MSG_ASSIGN_MISSION,
                                        // 0, // msgId
                                        rover.id, // roverId
                                        seq, // seq d
                                        mission // payload
                        );

                        if (protocol.reliableSend(msg, rover.addr, true)) {
                                System.out.println("[Nave-Mãe] Missão " + (seq) +
                                                " atribuída ao Rover " + rover.id +
                                                " (task " + mission.task + ", prioridade " +
                                                mission.priority + ")");
                                missionsAssigned[i] = true;
                                missionRovers[i] = rover.id;
                                rover.waiting = false;
                                return true;
                        } else {
                                System.out.println("[Nave-Mãe] ERRO: Falha ao atribuir missão " +
                                                (seq) + " ao Rover " + rover.id);
                                return false;
                        }
                }

                System.out.println("[Nave-Mãe] Nenhuma missão compatível disponível para Rover " +
                                rover.id);
                return false;
        }

        public String getMissionsAsJson() {
                StringBuilder json = new StringBuilder();
                json.append("{\"missions\":[");
                
                boolean first = true;
                for (int i = 0; i < TOTAL_MISSIONS; i++) {
                    if (!first) json.append(",");
                    first = false;
                    
                    AssignMissionPayload mission = missionPayloads[i];
                    json.append("{");
                    json.append("\"id\":").append(i + 1).append(",");
                    json.append("\"task\":\"").append(mission.task.name()).append("\",");
                    json.append("\"durationSeconds\":").append(mission.durationSeconds).append(",");
                    json.append("\"priority\":").append(mission.priority).append(",");
                    json.append("\"assigned\":").append(missionsAssigned[i]).append(",");
                    json.append("\"roverId\":").append(missionsAssigned[i] ? missionRovers[i] : "null");
                    json.append("}");
                }
                
                json.append("]}");
                return json.toString();
            }
}