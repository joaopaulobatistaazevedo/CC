package mothership;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import common.payloads.TelemetryPayload;
import mothership.MissionManager.MissionInfo;
import mothership.MissionManager.MissionStatus;
import mothership.RoverManager.RoverInfo;

/**
 * API REST para observação do estado da missão (Thread-Safe)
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
        
        server.createContext("/api/rovers", new RoversHandler());
        server.createContext("/api/missions", new MissionsHandler());
        server.createContext("/api/status", new StatusHandler());
        server.createContext("/api/telemetry", new TelemetryHandler());
        
        server.setExecutor(null);
    }
    
    public void start() {
        server.start();
        System.out.println("\n╔══════════════════════════════════════════════════════╗");
        System.out.println("║       API REST INICIADA - GROUND CONTROL READY         ║");
        System.out.println("╠══════════════════════════════════════════════════════╣");
        System.out.println("║  Porta: " + port + "                                           ║");
        System.out.println("║                                                        ║");
        System.out.println("║  Endpoints disponíveis:                                ║");
        System.out.println("║    GET http://localhost:" + port + "/api/rovers                ║");
        System.out.println("║    GET http://localhost:" + port + "/api/missions              ║");
        System.out.println("║    GET http://localhost:" + port + "/api/status                ║");
        System.out.println("║    GET http://localhost:" + port + "/api/telemetry             ║");
        System.out.println("║                                                        ║");
        System.out.println("║  Abra o Ground Control em:                             ║");
        System.out.println("║    ground-control.html                                 ║");
        System.out.println("╚══════════════════════════════════════════════════════╝\n");
    }
    
    public void stop() {
        server.stop(0);
        System.out.println("[API] Servidor HTTP encerrado");
    }
    
    private String telemetryToJson(TelemetryPayload t) {
        if (t == null) return "null";
        
        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"position\":{");
        json.append("\"x\":").append(t.position.x).append(",");
        json.append("\"y\":").append(t.position.y);
        json.append("},");
        json.append("\"speed\":").append(t.speed).append(",");
        json.append("\"distanceTraveled\":").append(t.distanceTraveled).append(",");
        json.append("\"battery\":").append(t.battery).append(",");
        json.append("\"consumption\":").append(t.consumption).append(",");
        json.append("\"temperature\":").append(t.temperature).append(",");
        json.append("\"pressure\":").append(t.pressure).append(",");
        json.append("\"radiation\":").append(t.radiation).append(",");
        json.append("\"status\":\"").append(t.status != null ? t.status.name() : "UNKNOWN").append("\",");
        json.append("\"timestamp\":").append(t.timestamp).append(",");
        json.append("\"uptime\":").append(t.uptime);
        json.append("}");
        
        return json.toString();
    }
    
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
                
                MissionInfo assignedMission = missionManager.findActiveMissionByRover(rover.id);
                int missionId = (assignedMission != null) ? assignedMission.payload.missionId : -1;
                
                json.append("{");
                json.append("\"id\":").append(rover.id).append(",");
                json.append("\"registered\":").append(rover.isRegistered()).append(",");
                json.append("\"waiting\":").append(rover.isWaiting()).append(",");
                json.append("\"currentMissionId\":").append(missionId).append(",");
                
                json.append("\"capabilities\":[");
                List<common.MessageFormat.RoverCapability> caps = rover.getCapabilities();
                for (int j = 0; j < caps.size(); j++) {
                    if (j > 0) json.append(",");
                    json.append("\"").append(caps.get(j).name()).append("\"");
                }
                json.append("],");
                
                InetSocketAddress addr = rover.getAddress();
                json.append("\"address\":\"").append(addr != null ? addr.toString() : "null").append("\",");
                
                json.append("\"telemetry\":");
                json.append(telemetryToJson(rover.getLastTelemetry()));
                
                json.append("}");
            }
            
            json.append("]}");
            
            sendResponse(exchange, 200, json.toString());
        }
    }
    
    class TelemetryHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            
            StringBuilder json = new StringBuilder();
            json.append("{\"telemetry\":[");
            
            List<RoverInfo> rovers = roverManager.getAllRovers();
            boolean first = true;
            
            for (RoverInfo rover : rovers) {
                if (!first) json.append(",");
                first = false;
                
                json.append("{");
                json.append("\"roverId\":").append(rover.id).append(",");
                json.append("\"data\":");
                json.append(telemetryToJson(rover.getLastTelemetry()));
                json.append("}");
            }
            
            json.append("]}");
            
            sendResponse(exchange, 200, json.toString());
        }
    }
    
    class MissionsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
    
            StringBuilder json = new StringBuilder();
            json.append("{\"missions\":[");
    
            List<MissionInfo> missionList = missionManager.getAllMissions();
            boolean first = true;
            for (MissionInfo mission : missionList) {
                if (!first) json.append(",");
                first = false;
    
                json.append("{");
                json.append("\"id\":").append(mission.payload.missionId).append(",");
                json.append("\"task\":\"").append(mission.payload.task.name()).append("\",");
                json.append("\"priority\":").append(mission.payload.priority).append(",");
                json.append("\"duration\":").append(mission.payload.durationSeconds).append(",");
                json.append("\"status\":\"").append(mission.getStatus().name()).append("\",");
                json.append("\"progress\":").append(mission.getProgress()).append(",");

                String summary = mission.getCurrentSummary();
                if (summary != null && !summary.isEmpty()) {
                    String escapedSummary = summary
                        .replace("\"", "\\\"")
                        .replace("\n", "\\n");
                    json.append("\"currentSummary\":\"").append(escapedSummary).append("\",");
                }
                
                long start = mission.getStartTime();
                if (start > 0) {
                    json.append("\"startTime\":").append(start).append(",");
                    json.append("\"lastUpdate\":").append(mission.getLastUpdate()).append(",");
                    
                    if (mission.getStatus() == MissionStatus.COMPLETED && mission.getEndTime() > 0) {
                        long durationMs = mission.getEndTime() - start;
                        json.append("\"completionTime\":").append(mission.getEndTime()).append(",");
                        json.append("\"actualDuration\":").append(durationMs / 1000).append(",");
                    } else if (mission.getStatus() == MissionStatus.IN_PROGRESS) {
                        long elapsedMs = System.currentTimeMillis() - start;
                        json.append("\"elapsed\":").append(elapsedMs / 1000).append(",");
                    }
                }
                
                int roverId = mission.getRoverId();
                json.append("\"roverId\":");
                if (roverId >= 0) {
                    json.append(roverId);
                } else {
                    json.append("null");
                }
                
                json.append("}");
            }
    
            json.append("],");
            
            int pending = 0, inProgress = 0, completed = 0, failed = 0;
            for (MissionInfo m : missionList) {
                switch (m.getStatus()) {
                    case PENDING -> pending++;
                    case IN_PROGRESS -> inProgress++;
                    case COMPLETED -> completed++;
                    case FAILED -> failed++;
                    default -> {}
                }
            }
            
            json.append("\"stats\":{");
            json.append("\"total\":").append(missionList.size()).append(",");
            json.append("\"pending\":").append(pending).append(",");
            json.append("\"inProgress\":").append(inProgress).append(",");
            json.append("\"completed\":").append(completed).append(",");
            json.append("\"failed\":").append(failed);
            json.append("}");
            
            json.append("}");
    
            sendResponse(exchange, 200, json.toString());
        }
    }
    
    class StatusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            new MissionsHandler().handle(exchange);
        }
    }
    
    private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}