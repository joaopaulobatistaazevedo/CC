package rover;

import java.io.IOException;

import common.Config;
import common.payloads.TelemetryPayload;
import protocol.ProtocoloTSClient;

/**
 * Encarregue de enviar a telemetria a partir do protocolo, com uma thread dedicada
 * O transporte aqui é "emprestado", existe independente em context
 */
public class TelemetryStream {
    private final int roverId;
    private final TelemetryState state;
    private final ProtocoloTSClient proto;
    private Thread thread;
    private volatile boolean running = false;

    public TelemetryStream(int roverId,
                          TelemetryState state,
                          ProtocoloTSClient proto) {
        this.roverId = roverId;
        this.state = state;
        this.proto = proto;
    }

    public void start() throws IOException {
        proto.start(); // TCP connect + handshake
        running = true;
        thread = new Thread(this::loop, "TelemetryClient-" + roverId);
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * ✅ ATUALIZADO: Chama state.tick() antes de enviar telemetria
     * Isto atualiza bateria, ambiente, temperatura automaticamente
     */
    private void loop() {
        while (running) {
            try {
                // ✅ Atualizar estado baseado no tempo decorrido
                state.tick();
                
                // Gerar payload e enviar
                TelemetryPayload payload = state.toPayload();
                proto.sendTelemetry(payload);
                
                Thread.sleep(Config.TELEMETRY_RATE_MS);
            } catch (IOException e) {
                System.err.println("[TelemetryClient] Connection lost for rover " 
                                 + roverId + ": " + e.getMessage());
                System.err.println("[TelemetryClient] Telemetry stream terminated.");
                break;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[TelemetryClient] Interrupted for rover " + roverId);
                break;
            }
        }
        proto.close();
        System.out.println("[TelemetryClient] Stopped for rover " + roverId);
    }

    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(Config.THREAD_JOIN_TIMEOUT_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}