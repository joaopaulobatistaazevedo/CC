package mothership;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import mothership.RoverManager.RoverInfo;

/**
 * API REST para observação do estado da missão
 * Expõe endpoints HTTP para consulta de rovers, missões e telemetria
 */
public class ObservationAPI {
    
    private final HttpServer server;
    private final RoverManager roverManager;
    private final MissionManager missionManager;
    private final int port;
    
    public ObservationAPI(int port, RoverManager roverManager, MissionManager missionManager) throws IOException {
        this.port = port;
        this.roverManager = roverManager;
        this.missionManager = missionManager;
        
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        
        // Registar endpoints
        server.createContext("/api/rovers", new RoversHandler());
        server.createContext("/api/missions", new MissionsHandler());
        server.createContext("/api/status", new StatusHandler());
        
        server.setExecutor(null);
    }
    
    public void start() {
        server.start();
        System.out.println("\n╔════════════════════════════════════════════════════════╗");
        System.out.println("║       API REST INICIADA - GROUND CONTROL READY         ║");
        System.out.println("╠════════════════════════════════════════════════════════╣");
        System.out.println("║  Porta: " + port + "                                           ║");
        System.out.println("║                                                        ║");
        System.out.println("║  Endpoints disponíveis:                                ║");
        System.out.println("║    GET http://localhost:" + port + "/api/rovers                ║");
        System.out.println("║    GET http://localhost:" + port + "/api/missions              ║");
        System.out.println("║    GET http://localhost:" + port + "/api/status                ║");
        System.out.println("║                                                        ║");
        System.out.println("║  Abra o Ground Control em:                             ║");
        System.out.println("║    ground-control.html                                 ║");
        System.out.println("╚════════════════════════════════════════════════════════╝\n");
    }
    
    public void stop() {
        server.stop(0);
        System.out.println("[API] Servidor HTTP encerrado");
    }
    
    /**
     * Handler para /api/rovers - Lista todos os rovers e seu estado
     */
    class RoversHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            
            StringBuilder json = new StringBuilder();
            json.append("{\"rovers\":[");
            
            List<RoverInfo> rovers = roverManager.getAllRovers();
            for (int i = 0; i < rovers.size(); i++) {
                RoverInfo rover = rovers.get(i);
                if (i > 0) json.append(",");
                
                json.append("{");
                json.append("\"id\":").append(rover.id).append(",");
                json.append("\"registered\":").append(rover.registered).append(",");
                json.append("\"waiting\":").append(rover.waiting).append(",");
                json.append("\"capabilities\":[");
                
                for (int j = 0; j < rover.capabilities.size(); j++) {
                    if (j > 0) json.append(",");
                    json.append("\"").append(rover.capabilities.get(j).name()).append("\"");
                }
                
                json.append("],");
                json.append("\"address\":\"").append(rover.addr).append("\"");
                json.append("}");
            }
            
            json.append("]}");
            
            sendResponse(exchange, 200, json.toString());
        }
    }
    
    /**
     * Handler para /api/missions - Lista missões atribuídas
     */
    class MissionsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
    
            StringBuilder json = new StringBuilder();
            json.append("{\"missions\":[");
    
            List<MissionManager.MissionInfo> missionList = missionManager.getAllMissions();
            boolean first = true;
            for (MissionManager.MissionInfo mission : missionList) {
                if (!first) json.append(",");
                first = false;
    
                json.append("{");
                json.append("\"id\":").append(mission.id).append(",");
                json.append("\"task\":\"").append(mission.payload.task.name()).append("\",");
                json.append("\"priority\":").append(mission.payload.priority).append(",");
                json.append("\"status\":\"").append(mission.status).append("\",");
                json.append("\"progress\":").append(mission.progress).append(",");
                json.append("\"roverId\":").append(mission.roverId >= 0 ? mission.roverId : "null");
                json.append("}");
            }
    
            json.append("]}");
    
            sendResponse(exchange, 200, json.toString());
        }
    }
    
    
    /**
     * Handler para /api/status - Status geral do sistema
     */
    class StatusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            
            List<RoverInfo> rovers = roverManager.getAllRovers();
            int activeRovers = 0;
            int waitingRovers = 0;
            int activeMissions = 0;
            
            for (RoverInfo rover : rovers) {
                if (rover.registered) activeRovers++;
                if (rover.waiting) waitingRovers++;
                if (!rover.waiting && rover.registered) activeMissions++;
            }
            
            String json = String.format(
                "{\"total_rovers\":%d,\"active_rovers\":%d,\"waiting_rovers\":%d,\"busy_rovers\":%d,\"active_missions\":%d}",
                rovers.size(), activeRovers, waitingRovers, activeRovers - waitingRovers, activeMissions
            );
            
            sendResponse(exchange, 200, json);
        }
    }
    
    /**
     * Envia resposta HTTP
     */
    private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }
}