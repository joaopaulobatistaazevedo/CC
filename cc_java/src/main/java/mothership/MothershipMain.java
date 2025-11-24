package mothership;

import java.io.IOException;

import common.Config;
import common.MessageFormat.MessageType;
import mothership.MothershipHandlers.CompleteHandler;
import mothership.MothershipHandlers.ProgressHandler;
import mothership.MothershipHandlers.RequestMissionHandler;

/**
 * Classe principal da Nave-Mãe
 */
public class MothershipMain {

    public static void main(String[] args) {
        ObservationAPI api = null;
        try {
            // Criar contexto da nave-mãe
            MothershipContext ctx = new MothershipContext(
                Config.MOTHERSHIP_UDP_PORT, 
                Config.ACK_TIMEOUT_SECONDS, 
                Config.MAX_RETRIES
            );

            // Registar handlers
            ctx.registerHandler(MessageType.MSG_REQUEST_MISSION, new RequestMissionHandler());
            ctx.registerHandler(MessageType.MSG_MISSION_PROGRESS, new ProgressHandler());
            ctx.registerHandler(MessageType.MSG_MISSION_COMPLETE, new CompleteHandler());

            // Iniciar API REST
            api = new ObservationAPI(Config.API_REST_PORT, ctx.getRoverManager(), ctx.getMissionManager());
            api.start();

            final ObservationAPI finalApi = api;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[Nave-Mãe] A encerrar...");
                finalApi.stop();
                ctx.stop();
            }));

            ctx.run();

        } catch (IOException e) {
            System.err.println("Erro de I/O: " + e.getMessage());
            if (api != null) {
                api.stop();
            }
            System.exit(1);
        }
    }
}