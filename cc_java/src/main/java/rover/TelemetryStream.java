package rover;

import common.payloads.TelemetryPayload;
import protocol.ProtocoloTSClient;

import java.io.IOException;

// Encarregue de enviar a telemetria a partir do protocolo, com uma thread dedicada
// O transporte aqui é "emprestado", existe independente em context
public class TelemetryStream {

    private static final int TELEM_RATE_MS = 1000;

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

    // envia a telemetria em paralelo a execução de context
    public void start() throws IOException {
        proto.start(); // TCP connect + handshake
        running = true;
        thread = new Thread(this::loop, "TelemetryClient-" + roverId);
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        while (running) {
            try {
                TelemetryPayload payload = state.toPayload();
                proto.sendTelemetry(payload);
                Thread.sleep(TELEM_RATE_MS);
            } catch (IOException e) {
                System.err.println("[TelemetryClient] Error sending telemetry for rover "
                        + roverId + ": " + e.getMessage());
                // aqui podes decidir se sais ou continuas
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        proto.close();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
