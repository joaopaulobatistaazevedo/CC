package rover;

import java.io.IOException;

import common.MessageFormat.Message;
import common.payloads.AssignMissionPayload;
import rover.RoverContext.MessageHandler;

/**
 * Handlers de mensagens do Rover
 */
public class RoverHandlers {

    /**
     * Handler para mensagens de atribuição de missão
     */
    public static class AssignMissionHandler implements MessageHandler<AssignMissionPayload> {
        @Override
        public void handle(RoverContext ctx, Message<AssignMissionPayload> msg) throws IOException {
            AssignMissionPayload assign = msg.payload;

            if (assign == null) {
                System.err.println("[Rover " + ctx.getRoverId() + "] ERRO: Payload vazio em AssignMission");
                return;
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] Missão " +
                    msg.seq + " atribuída!");
            System.out.println("  - Task: " + assign.task);
            System.out.println("  - Duração: " + assign.durationSeconds + "s");
            System.out.println("  - Intervalo: " + assign.updateIntervalSeconds + "s");
            System.out.println("  - Prioridade: " + assign.priority);
            System.out.println("  - Localização: " + assign.location);

            // Confirmar receção
            ctx.sendAck(msg.seq);

            // Executar missão
            executeMission(ctx, msg.seq, assign);

            // Pedir nova missão
            System.out.println("[Rover " + ctx.getRoverId() + "] A aguardar nova missão...");
            if (!ctx.sendRequestMission()) {
                System.out.println("[Rover " + ctx.getRoverId() +
                        "] AVISO: Falha ao pedir nova missão");
            }
        }

        /**
         * Simula execução de missão com envio de progresso
         */
        private void executeMission(RoverContext ctx, int seq, AssignMissionPayload assign) throws IOException {

            System.out.println("[Rover " + ctx.getRoverId() + "] A executar missão " +
                    seq + " (duração: " + assign.durationSeconds +
                    "s, update: " + assign.updateIntervalSeconds + "s)...");

            int totalUpdates = assign.durationSeconds / assign.updateIntervalSeconds;
            if (totalUpdates == 0)
                totalUpdates = 1;

            for (int i = 0; i <= totalUpdates; i++) {
                int percent = (i * 100) / totalUpdates;

                System.out.println("[Rover " + ctx.getRoverId() + "] Progresso: " + percent + "%");

                if (!ctx.sendProgress(seq, percent)) {
                    System.out.println("[Rover " + ctx.getRoverId() +
                            "] ERRO: Falha ao enviar progresso da missão " + seq);
                    return;
                }

                if (i < totalUpdates) {
                    try {
                        Thread.sleep(assign.updateIntervalSeconds * 1000L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        System.out.println("[Rover " + ctx.getRoverId() +
                                "] Missão interrompida");
                        return;
                    }
                }
            }

            String summary = String.format("Missão %d (%s) concluída com sucesso!",
                    seq, assign.task);

            if (!ctx.sendComplete(seq, summary)) {
                System.out.println("[Rover " + ctx.getRoverId() +
                        "] ERRO: Falha ao enviar conclusão da missão " + seq);
                return;
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] Missão " +
                    seq + " concluída com sucesso!");
        }
    }
}