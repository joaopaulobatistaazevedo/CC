package mothership;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.Message;
import common.MessageFormat.RoverCapability;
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

            System.out.println("[DEBUG] RequestMissionHandler: roverId=" + msg.roverId);
            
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
     * Handler para progresso de missão
     */
    public static class ProgressHandler implements MessageHandler<MissionProgressPayload> {
        @Override
        public void handle(MothershipContext ctx, Message<MissionProgressPayload> msg, InetSocketAddress sender) {
            MissionProgressPayload progress = msg.payload;
            int roverId = msg.roverId;
            
            System.out.println("[DEBUG] ProgressHandler: roverId=" + roverId + 
                             ", progress=" + progress.progressPercent + "%" +
                             ", summary='" + progress.summary + "'");
            
            // Exibir summary se disponível
            String summaryInfo = "";
            if (progress.summary != null && !progress.summary.isEmpty()) {
                summaryInfo = " - " + progress.summary;
                System.out.printf("[Nave-Mãe] Rover %d: %s%n", roverId, progress.summary);
            }
            
            ctx.getMissionManager().updateMissionProgress(progress.missionId, progress.progressPercent, progress.summary);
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
            
            System.out.println("[DEBUG] CompleteHandler: roverId=" + roverId + 
                             ", summary='" + complete.summary + "'");
            
            MissionInfo mission = ctx.getMissionManager().findMissionById(complete.missionId);

            if (mission != null) {
                System.out.printf("[Nave-Mãe] Rover %d completou missão %d: %s%n",
                        roverId, mission.payload.missionId, complete.summary);
                
              
                mission.updateProgress(100, complete.summary);
            } else {
                System.out.println("[DEBUG] ERRO: Missão não encontrada para rover " + roverId);
            }

            RoverInfo rover = ctx.getRoverManager().findRover(roverId);
            if (rover != null) {
                rover.waiting = true;
                System.out.println("[DEBUG] Rover " + roverId + " -> waiting = true");
            }
        }
    }
    
}