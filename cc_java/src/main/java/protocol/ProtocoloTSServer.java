package protocol;

import common.payloads.TelemetryPayload;

/**
 * Funções de ajuda para o protocolo de Telemetria (TS).
 */
public final class ProtocoloTSServer {

    private ProtocoloTSServer() {}

    /**
     * Converte bytes recebidos num TelemetryPayload.
     */
    public static TelemetryPayload decodeTelemetry(byte[] data) {
        TelemetryPayload payload = new TelemetryPayload();
        payload.deserialize(data);
        return payload;
    }
}