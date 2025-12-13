package rover;

import java.io.IOException;

import common.Config;
import common.payloads.TelemetryPayload;
import protocol.ProtocoloTSClient;

/**
 * Encarregue de enviar a telemetria a partir do protocolo, com uma thread dedicada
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
     * Chama state.tick() antes de enviar telemetria
     * Isto atualiza bateria, ambiente, temperatura automaticamente
     */
    private void loop() {
        while (running) {
            try {
                // Atualizar estado baseado no tempo decorrido
                state.tick();
                
                // Gerar payload e enviar
                TelemetryPayload payload = state.toPayload();
                proto.sendTelemetry(payload);
                
                Thread.sleep(Config.TELEMETRY_RATE_MS);
            } catch (IOException e) {
                System.err.println("[TelemetryClient] Conexão perdida para rover " 
                                 + roverId + ": " + e.getMessage());
                System.err.println("[TelemetryClient] Telemetry stream terminada.");
                break;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[TelemetryClient] Interrompida para " + roverId);
                break;
            }
        }
        proto.close();
        System.out.println("[TelemetryClient] Desligada para " + roverId);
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