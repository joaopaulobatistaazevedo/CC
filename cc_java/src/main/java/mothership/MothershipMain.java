package mothership;

import java.io.IOException;

import common.MessageFormat.MessageType;
import mothership.MothershipHandlers.AckHandler;
import mothership.MothershipHandlers.CompleteHandler;
import mothership.MothershipHandlers.ProgressHandler;
import mothership.MothershipHandlers.RequestMissionHandler;

/**
 * Classe principal da Nave-Mãe
 */
public class MothershipMain {

    private static final int NAVE_PORT = 5000;
    private static final int API_PORT = 8080;
    private static final int ACK_TIMEOUT = 10;
    private static final int MAX_RETRIES = 5;

    public static void main(String[] args) {
        ObservationAPI api = null;
        try {
            // Criar contexto da nave-mãe
            MothershipContext ctx = new MothershipContext(NAVE_PORT, ACK_TIMEOUT, MAX_RETRIES);

            // Registar handlers
            ctx.registerHandler(MessageType.MSG_REQUEST_MISSION, new RequestMissionHandler());
            ctx.registerHandler(MessageType.MSG_ACK, new AckHandler());
            ctx.registerHandler(MessageType.MSG_MISSION_PROGRESS, new ProgressHandler());
            ctx.registerHandler(MessageType.MSG_MISSION_COMPLETE, new CompleteHandler());

            // Iniciar API REST
            api = new ObservationAPI(API_PORT, ctx.getRoverManager(), ctx.getMissionManager());
            api.start();

            final ObservationAPI finalApi = api;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[Nave-Mãe] A encerrar...");
                if (finalApi != null) {
                    finalApi.stop();
                }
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