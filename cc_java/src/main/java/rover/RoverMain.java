package rover;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import common.Config;
import common.MessageFormat.MessageType;
import common.MessageFormat.RoverCapability;
import rover.RoverHandlers.AssignMissionHandler;

/**
 * Classe principal do Rover
 */
public class RoverMain {

    public static void main(String[] args) {
        if (args.length < 4) {  // ← MUDOU de 3 para 4
            System.out.println("Uso: java RoverMain <ROVER_ID> <PORTA> <MOTHERSHIP_IP> <CAP1> [CAP2] ... [CAP" + Config.MAX_CAPABILITIES + "]");
            System.out.println("Capacidades disponíveis:");
            System.out.println("  0 ou CAMERA    - Câmera para captura de imagens");
            System.out.println("  1 ou DRILL     - Broca para perfuração");
            System.out.println("  2 ou ANALYSIS  - Unidade de análise");
            System.out.println("  3 ou WEATHER   - Sensor meteorológico");
            System.out.println();
            System.out.println("Exemplo: java RoverMain 1 6000 10.0.0.2 CAMERA DRILL");  // ← ATUALIZADO
            System.exit(1);
        }

        try {
            int roverId = Integer.parseInt(args[0]);
            int roverPort = Integer.parseInt(args[1]);
            String mothershipIp = args[2];  // ← NOVO
            int numCaps = args.length - 3;  // ← MUDOU de 2 para 3

            if (numCaps > Config.MAX_CAPABILITIES) {
                System.out.println("Erro: máximo de " + Config.MAX_CAPABILITIES + " capacidades permitidas");
                System.exit(1);
            }

            List<RoverCapability> caps = new ArrayList<>();

            for (int i = 0; i < numCaps; i++) {
                RoverCapability cap = parseCapability(args[i + 3]);  // ← MUDOU de 2 para 3
                if (cap == null) {
                    System.out.println("Erro: capacidade inválida (" + args[i + 3] + ")");  // ← MUDOU
                    System.out.println("Use: CAMERA, DRILL, ANALYSIS, WEATHER ou 0-3");
                    System.exit(1);
                }

                // Evitar duplicados
                if (!caps.contains(cap)) {
                    caps.add(cap);
                } else {
                    System.out.println("Aviso: Capacidade duplicada ignorada: " + cap.name());
                }
            }

            if (caps.isEmpty()) {
                System.out.println("Erro: Nenhuma capacidade válida fornecida");
                System.exit(1);
            }

            System.out.println("[Rover " + roverId + "] Capacidades registadas: " + caps);

            // Criar contexto do rover
            RoverContext ctx = new RoverContext(
                    roverId,
                    roverPort,
                    caps,
                    caps.size(),
                    mothershipIp,                  // ← USA IP DO ARGUMENTO
                    Config.MOTHERSHIP_UDP_PORT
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
            System.out.println("Exemplo: java RoverMain 1 6000 10.0.0.2 CAMERA");  // ← ATUALIZADO
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Erro de I/O: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Erro inesperado: " + e.getMessage());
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