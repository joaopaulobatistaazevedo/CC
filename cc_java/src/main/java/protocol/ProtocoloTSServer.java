package protocol;

import common.payloads.TelemetryPayload;

import java.nio.ByteBuffer;

/**
 * Funções de ajuda para o protocolo de Telemetria (TS).
 */
public final class ProtocoloTSServer {

    private ProtocoloTSServer() {}

    /**
     * Converte bytes recebidos num TelemetryPayload.
     * Deve ser o inverso exato de encodeTelemetry usado no cliente.
     */
    public static TelemetryPayload decodeTelemetry(byte[] data) {
        ByteBuffer buffer = ByteBuffer.wrap(data);
        TelemetryPayload payload = new TelemetryPayload();
        payload.deserialize(buffer);
        return payload;
    }
}
