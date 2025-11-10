package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.Message;
import common.MessageFormat.RoverCapability;
import common.payloads.AckPayload;
import common.payloads.MissionCompletePayload;
import common.payloads.MissionProgressPayload;
import common.payloads.RequestMissionPayload;
import mothership.MissionManager.MissionInfo;
import mothership.MothershipContext.MessageHandler;
import mothership.RoverManager.RoverInfo;

/**
 * Handlers de mensagens da Nave-Mãe
 */
public class MothershipHandlers {

    /**
     * Handler para pedidos de missão
     */
    public static class RequestMissionHandler implements MessageHandler<RequestMissionPayload> {

        @Override
        public void handle(MothershipContext ctx, Message<RequestMissionPayload> msg, InetSocketAddress sender)
                throws IOException {

            RequestMissionPayload payload = msg.payload;
            if (payload == null) {
                System.err.println("[Nave-Mãe] Payload vazio na mensagem de RequestMission.");
                return;
            }

            int roverId = msg.roverId;
            RoverInfo rover = ctx.getRoverManager().findRover(roverId);

            List<RoverCapability> caps = new ArrayList<>(payload.capabilities);

            if (rover == null) {
                // Rover novo → registar
                ctx.getRoverManager().registerRover(roverId, caps, sender);
                rover = ctx.getRoverManager().findRover(roverId);
                System.out.println(
                        "[Nave-Mãe] Novo rover " + roverId + " registado com " + caps.size() + " capacidades.");
            } else {
                // Rover já existente ->atualizar
                rover.addr = sender;
                rover.waiting = true;

                if (!caps.isEmpty()) {
                    rover.capabilities = new ArrayList<>(caps);
                }

                System.out.println("[Nave-Mãe] Rover " + roverId + " solicitou nova missão");
            }

            if (rover != null) {
                ctx.getMissionManager().assignMissionToRover(ctx.getProtocol(), rover);
            }
        }

    }

    /**
     * Handler para ACKs
     */
    public static class AckHandler implements MessageHandler<AckPayload> {

        @Override
        public void handle(MothershipContext ctx, Message<AckPayload> msg, InetSocketAddress sender) {
            AckPayload ack = msg.payload;
            int roverId = msg.roverId;
    
            if (ack == null) {
                System.err.println("[Nave-Mãe] ACK recebido sem payload (rover " + roverId + ")");
                return;
            }
    
            MissionManager missionManager = ctx.getMissionManager();
    
            switch (ack.refType) {
                case MSG_ASSIGN_MISSION -> {
                    MissionInfo mission = missionManager.findMissionByRover(roverId);
                    if (mission != null && mission.status == MissionManager.MissionStatus.PENDING) {
                        mission.status = MissionManager.MissionStatus.IN_PROGRESS;
                        mission.startTime = System.currentTimeMillis();
                        System.out.printf("[Nave-Mãe] Rover %d confirmou receção da missão %d.%n",
                                roverId, mission.id);
                    }
                }
    
                case MSG_MISSION_PROGRESS -> {
                    System.out.printf("[Nave-Mãe] Rover %d confirmou receção do progresso (msg #%d).%n",
                            roverId, ack.refId);
                }
    
                case MSG_MISSION_COMPLETE -> {
                    System.out.printf("[Nave-Mãe] Rover %d confirmou receção da conclusão da missão (msg #%d).%n",
                            roverId, ack.refId);
                }
    
                default -> {
                    System.out.printf("[Nave-Mãe] ACK genérico recebido do rover %d (tipo %s, id %d).%n",
                            roverId, ack.refType, ack.refId);
                }
            }
        }
    }

    /**
     * Handler para progresso de missão
     */
    public static class ProgressHandler implements MessageHandler<MissionProgressPayload> {
        @Override
        public void handle(MothershipContext ctx, Message<MissionProgressPayload> msg, InetSocketAddress sender) {
            MissionProgressPayload progress = msg.payload;
            int roverId = msg.roverId;
            MissionManager missionManager = ctx.getMissionManager();
    
            MissionInfo mission = missionManager.findMissionByRover(roverId);
            if (mission != null) {
                mission.updateProgress(progress.progressPercent);
                System.out.printf("[Nave-Mãe] Rover %d - Missão %d: %d%%%n",
                        roverId, mission.id, mission.progress);
            }
        }
    }
    

    /**
     * Handler para conclusão de missão
     */
    public static class CompleteHandler implements MessageHandler<MissionCompletePayload> {
        @Override
        public void handle(MothershipContext ctx, Message<MissionCompletePayload> msg, InetSocketAddress sender) {
            MissionCompletePayload complete = msg.payload;
            int roverId = msg.roverId;
            MissionManager missionManager = ctx.getMissionManager();
    
            MissionInfo mission = missionManager.findMissionByRover(roverId);
            if (mission != null) {
                mission.updateProgress(100);
                System.out.printf("[Nave-Mãe] Rover %d completou missão %d: %s%n",
                        roverId, mission.id, complete.summary);
            }
    
            RoverInfo rover = ctx.getRoverManager().findRover(roverId);
            if (rover != null) {
                rover.waiting = true;
            }
        }
    }
    
}