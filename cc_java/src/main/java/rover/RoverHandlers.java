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
            System.out.println("[Rover " + ctx.getRoverId() + "] Missão recebida!");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Task: " + assign.task);
            System.out.println("[Rover " + ctx.getRoverId() + "]   Duração: " + assign.durationSeconds + "s");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Prioridade: " + assign.priority);
            System.out.println("[Rover " + ctx.getRoverId() + "] ═══════════════════════════════\n");

            // Confirmar receção
            ctx.sendAck(msg.seq);

            // Executar missão numa thread nova para pode continuar a receber heartbeats (ou outro tipo de msenagens)
            new Thread(() -> {
                try {
                    executeMission(ctx, msg.seq, assign);
                    
                    // Pedir nova missão após conclusão
                    System.out.println();
                    if (!ctx.sendRequestMission()) {
                        System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao pedir nova missão");
                    }
                } catch (IOException e) {
                    System.err.println("[Rover " + ctx.getRoverId() + "] Erro na execução da missão: " + e.getMessage());
                }
            }).start();

        }

        private void executeMission(RoverContext ctx, int seq, AssignMissionPayload assign) throws IOException {
            System.out.println("[Rover " + ctx.getRoverId() + "] Executando missão " + seq + "...");
            
            int totalUpdates = assign.durationSeconds / assign.updateIntervalSeconds;
            if (totalUpdates == 0)
                totalUpdates = 1;

            for (int i = 0; i <= totalUpdates; i++) {
                int percent = (i * 100) / totalUpdates;
                
                System.out.printf("[Rover %d] Progresso: %d%%%n", ctx.getRoverId(), percent);
                
                if (!ctx.sendProgress(seq, percent)) {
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

            String summary = String.format("Missão (%s) concluída!",  assign.task);
            
            if (!ctx.sendComplete(seq, summary)) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao enviar conclusão");
                return;
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Missão " + seq + " concluída!");
        }
    }
}