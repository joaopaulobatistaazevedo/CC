package rover;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import common.MessageFormat.MessageType;
import common.MessageFormat.RoverCapability;
import rover.RoverHandlers.AssignMissionHandler;

/**
 * Classe principal do Rover
 */
public class RoverMain {
    private static final int MAX_CAPS = 5;
    private static final int NAVE_MAE_PORT = 5001;
    // private static final int TELEMETRY_PORT = 5002;

    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Uso: java RoverMain <ROVER_ID> <PORTA> <CAP1> [CAP2] ... [CAP" + MAX_CAPS + "]");
            System.out.println("Capacidades disponíveis:");
            System.out.println("  0 ou CAMERA    - Câmera para captura de imagens");
            System.out.println("  1 ou DRILL     - Broca para perfuração");
            System.out.println("  2 ou ANALYSIS  - Unidade de análise");
            System.out.println("  3 ou WEATHER   - Sensor meteorológico");
            System.out.println();
            System.out.println("Exemplo: java RoverMain 1 6000 CAMERA DRILL");
            System.exit(1);
        }

        try {
            int roverId = Integer.parseInt(args[0]);
            int roverPort = Integer.parseInt(args[1]);
            int numCaps = args.length - 2;

            if (numCaps > MAX_CAPS) {
                System.out.println("Erro: máximo de " + MAX_CAPS + " capacidades permitidas");
                System.exit(1);
            }

            List<RoverCapability> caps = new ArrayList<>();
        

            for (int i = 0; i < numCaps; i++) {
                RoverCapability cap = parseCapability(args[i + 2]);
                if (cap == null) {
                    System.out.println("Erro: capacidade inválida (" + args[i + 2] + ")");
                    System.out.println("Use: CAMERA, DRILL, ANALYSIS, WEATHER ou 0-3");
                    System.exit(1);
                }

                // Evitar duplicados
                if (!caps.contains(cap)) { // evitar duplicados
                    caps.add(cap);
                } else {
                    System.out.println("Aviso: Capacidade duplicada ignorada: " + cap.name());
                }

                if (caps.isEmpty()) {
                    System.out.println("Erro: Nenhuma capacidade válida fornecida");
                    System.exit(1);
                }
                

            }

            System.out.println("[Rover " + roverId + "] Capacidades registadas: " + caps);

            // Criar contexto do rover
            RoverContext ctx = new RoverContext(
                    roverId,
                    roverPort,
                    caps,
                    caps.size(),
                    "127.0.0.1", // IP da nave-mãe
                    NAVE_MAE_PORT // Porta da nave-mãe
                    // TELEMETRY_PORT
            );

            // Registar handlers
            ctx.registerHandler(MessageType.MSG_ASSIGN_MISSION, new AssignMissionHandler());

            // Adicionar shutdown hook
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n[Rover " + roverId + "] A encerrar...");
                ctx.stop();
            }));

            // Executar loop principal
            ctx.run();

        } catch (NumberFormatException e) {
            System.out.println("Erro: ROVER_ID e PORTA devem ser números inteiros");
            System.out.println("Exemplo: java RoverMain 1 6000 CAMERA");
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Erro de I/O: " + e.getMessage());
            // e.printStackTrace();
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Erro inesperado: " + e.getMessage());
            // e.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Converte nome de capacidade para código
     */
    private static RoverCapability parseCapability(String s) {
        return switch (s.toUpperCase()) {
            case "0", "CAMERA" -> RoverCapability.CAP_CAMERA;
            case "1", "DRILL" -> RoverCapability.CAP_DRILL;
            case "2", "ANALYSIS" -> RoverCapability.CAP_ANALYSIS_UNIT;
            case "3", "WEATHER" -> RoverCapability.CAP_WEATHER_SENSOR;
            default -> null;
        };
    }
    

}