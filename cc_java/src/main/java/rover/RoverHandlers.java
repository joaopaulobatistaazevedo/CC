package rover;

import java.io.IOException;

import common.MessageFormat.Message;
import common.parameters.CaptureParams;
import common.parameters.SampleParams;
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

        /**
         * Gera summary de progresso baseado no tipo de missão e percentagem
         */
        private String generateProgressSummary(AssignMissionPayload assign, int percent, RoverContext ctx) {
            switch (assign.task) {
                case TASK_CAPTURE_IMAGES -> {
                    CaptureParams params = (CaptureParams) assign.param;
                    int photoCount = params != null ? params.photoCount : 5;
                    int photosTaken = (photoCount * percent) / 100;
                    
                    if (percent == 0) {
                        return String.format("Posicionando câmera e ajustando lentes...");
                    } else if (percent < 25) {
                        return String.format("Capturando imagens... %d/%d fotos", photosTaken, photoCount);
                    } else if (percent < 50) {
                        return String.format("Processando imagens... %d/%d completas", photosTaken, photoCount);
                    } else if (percent < 75) {
                        return String.format("Analisando qualidade das fotos... %d/%d verificadas", photosTaken, photoCount);
                    } else if (percent < 100) {
                        return String.format("Comprimindo dados para transmissão... %d%%", percent);
                    } else {
                        return String.format("Captura concluída! %d imagens armazenadas", photoCount);
                    }
                }
                
                case TASK_MAP_ZONE -> {
                    if (percent == 0) {
                        return "Iniciando mapeamento da zona...";
                    } else if (percent < 20) {
                        return String.format("Escaneando terreno... %d%% da área coberta", percent);
                    } else if (percent < 40) {
                        return String.format("Identificando características geológicas... %d%%", percent);
                    } else if (percent < 60) {
                        return String.format("Gerando modelo topográfico... %d%%", percent);
                    } else if (percent < 80) {
                        return String.format("Processando dados de elevação... %d%%", percent);
                    } else if (percent < 100) {
                        return String.format("Finalizando mapeamento... %d%%", percent);
                    } else {
                        return "Mapeamento completo! Mapa 3D gerado com sucesso";
                    }
                }
                
                case TASK_COLLECT_SAMPLE -> {
                    SampleParams params = (SampleParams) assign.param;
                    int sampleCount = params != null ? params.sampleCount : 3;
                    int samplesCollected = (sampleCount * percent) / 100;
                    
                    if (percent == 0) {
                        return "Preparando equipamento de perfuração...";
                    } else if (percent < 20) {
                        return String.format("Analisando solo... identificando pontos de coleta");
                    } else if (percent < 40) {
                        return String.format("Perfurando... amostra %d/%d em progresso", 
                                            Math.min(samplesCollected + 1, sampleCount), sampleCount);
                    } else if (percent < 60) {
                        return String.format("Extraindo amostras... %d/%d coletadas", samplesCollected, sampleCount);
                    } else if (percent < 80) {
                        return String.format("Armazenando amostras em containeres selados... %d/%d", 
                                            samplesCollected, sampleCount);
                    } else if (percent < 100) {
                        return String.format("Realizando análise preliminar... %d%%", percent);
                    } else {
                        return String.format("Coleta finalizada! %d amostras armazenadas e catalogadas", sampleCount);
                    }
                }
                
                case TASK_WEATHER_ANALYSIS -> {
                    if (percent == 0) {
                        return "Calibrando sensores atmosféricos...";
                    } else if (percent < 20) {
                        return String.format("Medindo temperatura e pressão... %d%%", percent);
                    } else if (percent < 40) {
                        return String.format("Analisando composição atmosférica... %d%%", percent);
                    } else if (percent < 60) {
                        return String.format("Detectando padrões de vento... %d%%", percent);
                    } else if (percent < 80) {
                        return String.format("Monitorando níveis de radiação... %d%%", percent);
                    } else if (percent < 100) {
                        return String.format("Compilando dados meteorológicos... %d%%", percent);
                    } else {
                        return "Análise meteorológica completa! Relatório gerado";
                    }
                }
                
                default -> {
                    return String.format("Executando missão... %d%%", percent);
                }
            }
        }

        private String generateFinalSummary(RoverContext ctx, AssignMissionPayload assign) {
            switch (assign.task) {
                case TASK_CAPTURE_IMAGES -> {
                    int numFotos = 0;
                    if (assign.param instanceof CaptureParams) {
                        numFotos = ((CaptureParams) assign.param).photoCount;
                    }
                    return String.format("Rover %d capturou %d imagens de alta resolução na área %s.",
                            ctx.getRoverId(), numFotos, assign.location != null ? assign.location.toString() : "desconhecida");
                }
                    
                case TASK_MAP_ZONE -> {
                    return String.format("Rover %d completou o mapeamento 3D da zona %s. Modelo topográfico gerado.",
                            ctx.getRoverId(), assign.location != null ? assign.location.toString() : "desconhecida");
                }
                    
                case TASK_COLLECT_SAMPLE -> {
                    int numSamples = 0;
                    if (assign.param instanceof SampleParams) {
                        numSamples = ((SampleParams) assign.param).sampleCount;
                    }
                    return String.format("Rover %d coletou %d amostras geológicas em %s. Análise concluída.",
                            ctx.getRoverId(), numSamples, assign.location != null ? assign.location.toString() : "desconhecida");
                }
                    
                case TASK_WEATHER_ANALYSIS -> {
                    return String.format("Rover %d finalizou análise meteorológica em %s. Condições atmosféricas registradas com sucesso.",
                            ctx.getRoverId(), assign.location != null ? assign.location.toString() : "desconhecida");
                }
                    
                default -> {
                    return String.format("Rover %d concluiu a missão (%s)!", ctx.getRoverId(), assign.task);
                }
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
                String progressSummary = generateProgressSummary(assign, percent, ctx);
                
                System.out.printf("[Rover %d] %s (%d%%)%n", ctx.getRoverId(), progressSummary, percent);
                
                System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar progresso: " + percent + "% - " + progressSummary);
                if (!ctx.sendProgress(missionId, percent, progressSummary)) {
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

            String finalSummary = generateFinalSummary(ctx, assign);
            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar complete: " + finalSummary);
            if (!ctx.sendComplete(missionId, finalSummary)) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ERRO ao enviar conclusão");
                return;
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Missão " + missionId + " concluída!");
        }
    }
}