package rover;

import java.io.IOException;

import common.Config;
import common.MessageFormat.Message;
import common.MessageFormat.RoverStatus;
import common.locations.Area;
import common.locations.Coord;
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

            System.out.println("\n[Rover " + ctx.getRoverId() + "] ╔═══════════════════════════════════╗");
            System.out.println("[Rover " + ctx.getRoverId() + "] Missão " + assign.missionId + " recebida!");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Task: " + assign.task);
            System.out.println("[Rover " + ctx.getRoverId() + "]   Duração: " + assign.durationSeconds + "s");
            System.out.println("[Rover " + ctx.getRoverId() + "]   Prioridade: " + assign.priority);
            System.out.println("[Rover " + ctx.getRoverId() + "] ╚═══════════════════════════════════╝\n");

            ctx.setWaitingForMission(false);

            // ✅ VERIFICAR BATERIA ANTES DE ACEITAR A MISSÃO
            Coord missionLocation = getTargetPosition(assign);
            
            boolean hasSufficientBattery = ctx.getTelemetryState().hasSufficientBatteryForMission(
                missionLocation,
                assign.durationSeconds
            );

            if (!hasSufficientBattery) {
                System.out.println("[Rover " + ctx.getRoverId() + 
                                 "] ⚠️ BATERIA INSUFICIENTE para completar missão " + 
                                 assign.missionId);
                System.out.println("[Rover " + ctx.getRoverId() + 
                                 "] 🔋 Indo recarregar antes de aceitar missão...\n");
                
                // Enviar ACK mesmo assim (missão foi recebida)
                try {
                    ctx.sendAck(msg.seq);
                } catch (IOException e) {
                    System.err.println("[Rover] Erro ao enviar ACK: " + e.getMessage());
                }

                // Criar thread para recarregar e depois executar missão
                final AssignMissionPayload missionPayload = assign;
                final int missionId = assign.missionId;
                
                new Thread(() -> {
                    try {
                        // 1. Ir recarregar
                        returnToBaseAndCharge(ctx);
                        
                        // 2. Verificar novamente se agora tem bateria
                        if (ctx.getTelemetryState().hasSufficientBatteryForMission(
                                missionLocation, assign.durationSeconds)) {
                            
                            System.out.println("[Rover " + ctx.getRoverId() + 
                                             "] ✅ Bateria recarregada! Iniciando missão " + 
                                             missionId);
                            executeMission(ctx, missionId, missionPayload);
                        } else {
                            System.err.println("[Rover " + ctx.getRoverId() + 
                                              "] ❌ ERRO: Mesmo após recarga, bateria insuficiente!");
                        }
                        
                    } catch (IOException e) {
                        System.err.println("[Rover] Erro: " + e.getMessage());
                    }
                    
                    requestNewMissionWithRetry(ctx);
                    
                }, "Mission-" + missionId + "-PreCharge").start();
                
                return;
            }

            // ✅ BATERIA SUFICIENTE - Aceitar e executar normalmente
            try {
                ctx.sendAck(msg.seq);
            } catch (IOException e) {
                System.err.println("[Rover] Erro ao enviar ACK: " + e.getMessage());
            }

            final AssignMissionPayload missionPayload = assign;
            final int missionId = assign.missionId;
            
            new Thread(() -> {
                try {
                    executeMission(ctx, missionId, missionPayload);
                } catch (IOException e) {
                    System.err.println("[Rover " + ctx.getRoverId() + "] Erro na missão: " + e.getMessage());
                }
                
                // Verificar missão abortada
                if (ctx.hasAbortedMission()) {
                    System.out.println("[Rover " + ctx.getRoverId() + "] 🔄 Há missão abortada! Retomando...");
                    try {
                        Integer abortedId = ctx.getAbortedMissionId();
                        AssignMissionPayload abortedPayload = (AssignMissionPayload) ctx.getAbortedMissionPayload();
                        if (abortedId != null && abortedPayload != null) {
                            executeMission(ctx, abortedId, abortedPayload);
                        }
                    } catch (IOException e) {
                        System.err.println("[Rover] Erro ao retomar missão: " + e.getMessage());
                    }
                }

                requestNewMissionWithRetry(ctx);
            }, "Mission-" + missionId).start();
        }

        /**
         * Pede nova missão com retry limitado
         */
        private void requestNewMissionWithRetry(RoverContext ctx) {
            int attempts = 0;
            int maxAttempts = 20;
            
            while (ctx.isRunning() && attempts < maxAttempts) {
                attempts++;
                System.out.println("[Rover " + ctx.getRoverId() + "] ⏳ Pedindo missão... (tentativa " + attempts + "/" + maxAttempts + ")");
                
                try {
                    ctx.sendRequestMission();
                    ctx.setWaitingForMission(true);
                    System.out.println("[Rover " + ctx.getRoverId() + "] Pedido enviado ✓");
                    return;
                } catch (IOException e) {
                    System.err.println("[Rover " + ctx.getRoverId() + "] Erro: " + e.getMessage());
                    try {
                        Thread.sleep(3000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            
            System.out.println("[Rover " + ctx.getRoverId() + "] ⚠️ Não conseguiu contactar Nave-Mãe após " + maxAttempts + " tentativas");
            try {
                handleMissionTimeout(ctx);
            } catch (IOException e) {
                System.err.println("[Rover " + ctx.getRoverId() + "] Erro ao voltar à base: " + e.getMessage());
            }
        }

        /**
         * ✅ ATUALIZADO: Vai para a estação de carregamento mais próxima
         */
        private static void returnToBaseAndCharge(RoverContext ctx) throws IOException {
            Coord currentPos = ctx.getTelemetryState().getPosition();
            
            // ✅ Encontrar estação mais próxima
            Coord nearestStation = ctx.getTelemetryState().findNearestChargingStation();
        
            System.out.println("\n[Rover " + ctx.getRoverId() + "] ╔═══════════════════════════════════╗");
            System.out.println("[Rover " + ctx.getRoverId() + "] 🔋 MODO DE RECARGA ATIVADO");
            System.out.printf("[Rover %d] Bateria atual: %.1f%%%n", ctx.getRoverId(), ctx.getTelemetryState().getBattery());
            System.out.printf("[Rover %d] Estação escolhida: (%.0f, %.0f)%n", 
                             ctx.getRoverId(), nearestStation.x, nearestStation.y);
            System.out.println("[Rover " + ctx.getRoverId() + "] ╚═══════════════════════════════════╝\n");
        
            // Viajar para base se não estiver lá
            if (!ctx.getTelemetryState().isAtChargingBase()) {
                System.out.println("[Rover " + ctx.getRoverId() + "] 🏠 Retornando à base de recarga...");
                travelToLocation(ctx, currentPos, nearestStation);
                ctx.setPosition(nearestStation);
            } else {
                System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Já estou na base de recarga");
            }
        
            // ✅ Recarregar até 100% - AGORA A RECARGA É AUTOMÁTICA via tick()
            System.out.println("[Rover " + ctx.getRoverId() + "] 🔌 Conectado à base. Iniciando recarga...");
            ctx.setStatus(RoverStatus.STATUS_RECHARGING);
        
            int lastLoggedPercent = -1;
        
            while (ctx.getTelemetryState().getBattery() < 100.0f) {
                try {
                    Thread.sleep(1000);
                
                    float battery = ctx.getTelemetryState().getBattery();
                    ctx.updateTelemetryState(nearestStation, RoverStatus.STATUS_RECHARGING, battery, 0.0f, false);
                
                    // Log a cada 10%
                    int currentPercent = (int)(battery / 10) * 10;
                    if (currentPercent != lastLoggedPercent) {
                        System.out.printf("[Rover %d] 🔋 Recarregando... %.1f%%%n", ctx.getRoverId(), battery);
                        lastLoggedPercent = currentPercent;
                    }
                
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        
            System.out.println("\n[Rover " + ctx.getRoverId() + "] ✅ BATERIA 100% CARREGADA!");
            System.out.println("[Rover " + ctx.getRoverId() + "] ╚═══════════════════════════════════╝\n");
        
            ctx.setStatus(RoverStatus.STATUS_READY);
            ctx.updateTelemetryState(nearestStation, RoverStatus.STATUS_READY, 100.0f, 0.0f, false);
        }

        /**
         * Chamado pelo loop principal quando timeout expira
         */
        public static void handleMissionTimeout(RoverContext ctx) throws IOException {
            System.out.println("[Rover " + ctx.getRoverId() + "] ⏱️ Timeout - sem missões disponíveis");
            
            Coord currentPos = ctx.getTelemetryState().getPosition();
            Coord base = new Coord(0, 0);
            
            if (!currentPos.equals(base)) {
                System.out.println("[Rover " + ctx.getRoverId() + "] 🏠 Retornando à base...");
                travelToLocation(ctx, currentPos, base);
                ctx.setPosition(base);
                ctx.setStatus(RoverStatus.STATUS_READY);
                ctx.updateTelemetryState(base, RoverStatus.STATUS_READY,
                                        ctx.getTelemetryState().getBattery(), 0.0f, false);
                System.out.println("[Rover " + ctx.getRoverId() + "] ✓ De volta à base");
            } else {
                System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Já estou na base");
            }
            
            ctx.setWaitingForMission(false);
            System.out.println("[Rover " + ctx.getRoverId() + "] 💤 Aguardando atribuição de missão pela Mothership...");
        }

        /**
         * ✅ REMOVIDA chamada manual a consumeBattery - agora é automático via tick()
         */
        private static void travelToLocation(RoverContext ctx, Coord start, Coord end) throws IOException {
            float dx = end.x - start.x;
            float dy = end.y - start.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);

            if (distance < 1.0f) return;

            System.out.println("[Rover " + ctx.getRoverId() + "] ═══════════════════════════════════");
            System.out.printf("[Rover %d] INICIANDO VIAGEM%n", ctx.getRoverId());
            System.out.printf("[Rover %d] Distancia: %.1f metros%n", ctx.getRoverId(), distance);
            System.out.printf("[Rover %d] De (%.0f, %.0f) -> (%.0f, %.0f)%n",
                    ctx.getRoverId(), start.x, start.y, end.x, end.y);
            System.out.println("[Rover " + ctx.getRoverId() + "] ═══════════════════════════════════\n");

            long travelTimeMs = (long) ((distance / Config.ROVER_SPEED) * 1000);
            long startTime = System.currentTimeMillis();
            long endTime = startTime + travelTimeMs;

            int lastLoggedPercent = -1;

            while (System.currentTimeMillis() < endTime) {
                long now = System.currentTimeMillis();
                float progress = Math.min(1.0f, (now - startTime) / (float) travelTimeMs);

                Coord currentPos = new Coord(
                    start.x + dx * progress,
                    start.y + dy * progress
                );

                // ✅ Bateria é consumida automaticamente via tick() em TelemetryStream
                float currentBattery = ctx.getTelemetryState().getBattery();

                ctx.updateTelemetryState(
                    currentPos,
                    RoverStatus.STATUS_TRAVELING,
                    currentBattery,
                    Config.ROVER_SPEED,
                    true
                );
        
                int progressPercent = (int)(progress * 100);
                if (progressPercent % Config.PROGRESS_LOG_INTERVAL == 0 && progressPercent != lastLoggedPercent) {
                    System.out.printf("[Rover %d] 📍 (%.0f, %.0f) - %d%% concluído (Bateria: %.1f%%)%n",
                            ctx.getRoverId(), currentPos.x, currentPos.y, progressPercent, currentBattery);
                    lastLoggedPercent = progressPercent;
                }

                try {
                    Thread.sleep(Config.MOVEMENT_UPDATE_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }

            ctx.setPosition(end);
            ctx.updateTelemetryState(end, RoverStatus.STATUS_READY,
                                    ctx.getTelemetryState().getBattery(), 0.0f, false);

            System.out.printf("\n[Rover %d] ✓ Chegou ao destino (%.0f, %.0f) - Bateria: %.1f%%%n\n",
                    ctx.getRoverId(), end.x, end.y, ctx.getTelemetryState().getBattery());
        }

        private String generateProgressSummary(AssignMissionPayload assign, int percent, RoverContext ctx) {
            switch (assign.task) {
                case TASK_CAPTURE_IMAGES -> {
                    CaptureParams params = (CaptureParams) assign.param;
                    int photoCount = params != null ? params.photoCount : 5;
                    int photosTaken = (photoCount * percent) / 100;
                    
                    if (percent == 0) {
                        return "Posicionando câmera e ajustando lentes...";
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
                        return "Analisando solo... identificando pontos de coleta";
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
                    return String.format("Rover %d finalizou análise meteorológica em %s. Condições atmosféricas registradas.",
                            ctx.getRoverId(), assign.location != null ? assign.location.toString() : "desconhecida");
                }
                    
                default -> {
                    return String.format("Rover %d concluiu a missão (%s)!", ctx.getRoverId(), assign.task);
                }
            }
        }

        private static Coord getTargetPosition(AssignMissionPayload assign) {
            if (assign.location instanceof Coord) {
                return (Coord) assign.location;
            } else if (assign.location instanceof Area) {
                Area area = (Area) assign.location;
                return new Coord(
                    (area.p1.x + area.p2.x) / 2,
                    (area.p1.y + area.p2.y) / 2
                );
            }
            return new Coord(0, 0);
        }

        /**
         * ✅ REMOVIDA chamada manual a consumeBattery - agora é automático via tick()
         */
        private void executeMission(RoverContext ctx, int missionId, AssignMissionPayload assign) throws IOException {
            Coord startPos = ctx.getTelemetryState().getPosition();
            Coord targetPos = getTargetPosition(assign);

            System.out.println("[Rover " + ctx.getRoverId() + "] Posição atual: " + startPos);
            System.out.println("[Rover " + ctx.getRoverId() + "] Destino: " + targetPos);

            // Verificar bateria antes de viajar
            if (ctx.getTelemetryState().isBatteryLow()) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ⚠️ BATERIA BAIXA! Voltando para base...");
                returnToBaseAndCharge(ctx);
            }

            if (!startPos.equals(targetPos)) {
                travelToLocation(ctx, startPos, targetPos);
                ctx.setPosition(targetPos);
            } else {
                System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Já estou no local da missão!");
            }

            System.out.println("[Rover " + ctx.getRoverId() + "] Executando missão " + missionId + "...");

            ctx.setStatus(RoverStatus.STATUS_BUSY);

            int totalUpdates = assign.durationSeconds / assign.updateIntervalSeconds;
            if (totalUpdates == 0) totalUpdates = 1;

            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " totalUpdates=" + totalUpdates +
                             " (duração=" + assign.durationSeconds + "s, intervalo=" + assign.updateIntervalSeconds + "s)");

            for (int i = 0; i <= totalUpdates; i++) {
                int percent = (i * 100) / totalUpdates;
                String progressSummary = generateProgressSummary(assign, percent, ctx);

                System.out.printf("[Rover %d] %s (%d%%) - Bateria: %.1f%%%n",
                        ctx.getRoverId(), progressSummary, percent, ctx.getTelemetryState().getBattery());

                try {
                    ctx.sendProgress(missionId, percent, progressSummary);
                } catch (IOException e) {
                    System.err.println("[Rover " + ctx.getRoverId() + "] Erro ao enviar progresso: " + e.getMessage());
                }

                if (i < totalUpdates) {
                    try {
                        Thread.sleep(assign.updateIntervalSeconds * 1000L);

                        // ✅ Bateria é consumida automaticamente via tick() em TelemetryStream

                        // Verificar se bateria ficou muito baixa
                        if (ctx.getTelemetryState().isBatteryLow()) {
                            System.out.println("[Rover " + ctx.getRoverId() + "] ⚠️ BATERIA CRÍTICA! Abortando missão e voltando para base...");

                            // Guardar missão abortada para retomar depois
                            ctx.setAbortedMission(missionId, assign, i);
                            System.out.println("[Rover " + ctx.getRoverId() + "] 💾 Missão " + missionId + " guardada para retomar (progresso: " + percent + "%)");

                            returnToBaseAndCharge(ctx);

                            // Retomar missão após recarga
                            if (ctx.hasAbortedMission()) {
                                System.out.println("[Rover " + ctx.getRoverId() + "] 🔄 Retomando missão " + missionId + " do ponto " + percent + "%...");
                                continue;
                            }
                            return;
                        }

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        System.out.println("[Rover " + ctx.getRoverId() + "] Missão interrompida");
                        return;
                    }
                }
            }

            String finalSummary = generateFinalSummary(ctx, assign);
            System.out.println("[DEBUG] Rover " + ctx.getRoverId() + " a enviar complete: " + finalSummary);

            // Tentar enviar complete várias vezes
            boolean sent = false;
            for (int attempt = 1; attempt <= 5 && !sent; attempt++) {
                try {
                    sent = ctx.sendComplete(missionId, finalSummary);
                    if (sent) {
                        System.out.println("[Rover " + ctx.getRoverId() + "] ✓ Missão " + missionId + " concluída!");
                        ctx.clearAbortedMission();
                        break;
                    }
                } catch (IOException e) {
                    System.err.println("[Rover " + ctx.getRoverId() + "] Erro ao enviar conclusão (tentativa " + attempt + "/5): " + e.getMessage());
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ie) {
                        break;
                    }
                }
            }

            if (!sent) {
                System.out.println("[Rover " + ctx.getRoverId() + "] ⚠️ Não conseguiu confirmar conclusão da missão " + missionId + ", mas continuando...");
            }
        }
    }
}