package rover;

import java.io.IOException;

import common.MessageFormat.Message;
import common.payloads.AssignMissionPayload;
import rover.RoverContext.MessageHandler;

/**
 * Handlers de mensagens do Rover
 */
public class RoverHandlers {

    public static class AssignMissionHandler implements MessageHandler<AssignMissionPayload> {
        
        @Override
        public void handle(RoverContext ctx, Message<AssignMissionPayload> msg) throws IOException {
            AssignMissionPayload assign = msg.payload;
            if (assign == null) {
                System.err.println("[Rover " + ctx.getRoverId() + "] ERRO: Payload vazio");
                return;
            }

            System.out.println("\n[Rover " + ctx.getRoverId() + "] ═══════════════════════════════");
            System.out.println("[Rover " + ctx.getRoverId() + "] Missão " + assign.missionId + " recebida!");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Task: " + assign.task);
            System.out.println("[Rover " + ctx.getRoverId() + "]   Duração: " + assign.durationSeconds + "s");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Prioridade: " + assign.priority);
            System.out.println("[Rover " + ctx.getRoverId() + "] ═══════════════════════════════\n");

            // Confirmar receção
            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar ACK para seq=" + msg.seq);
            ctx.sendAck(msg.seq);

            // Executar missão
            executeMission(ctx, assign.missionId, assign);

            // Pedir nova missão
            System.out.println();
            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a pedir nova missão");
            if (!ctx.sendRequestMission()) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao pedir nova missão");
            }
        }

        
        private void executeMission(RoverContext ctx, int missionId, AssignMissionPayload assign) throws IOException {
            System.out.println("[Rover " + ctx.getRoverId() + "] Executando missão " + missionId + "...");
            
            int totalUpdates = assign.durationSeconds / assign.updateIntervalSeconds;
            if (totalUpdates == 0)
                totalUpdates = 1;

            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " totalUpdates=" + totalUpdates + 
                             " (duração=" + assign.durationSeconds + "s, intervalo=" + assign.updateIntervalSeconds + "s)");
    
            for (int i = 0; i <= totalUpdates; i++) {
                int percent = (i * 100) / totalUpdates;
                System.out.printf("[Rover %d] Progresso: %d%%%n", ctx.getRoverId(), percent);
                
                System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar progresso: " + percent + "%");
                if (!ctx.sendProgress(missionId, percent)) {
                    System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao enviar progresso");
                    return;
                }

                if (i < totalUpdates) {
                    try {
                        Thread.sleep(assign.updateIntervalSeconds * 1000L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        System.out.println("[Rover " + ctx.getRoverId() + "] Missão interrompida");
                        return;
                    }
                }
            }

            String summary = String.format("Missão (%s) concluída!", assign.task);
            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar complete: " + summary);
            if (!ctx.sendComplete(missionId, summary)) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao enviar conclusão");
                return;
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Missão " + missionId + " concluída!");
        }
    }
}