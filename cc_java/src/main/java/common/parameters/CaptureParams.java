package common.parameters;

import java.nio.ByteBuffer;

/**
 * Parâmetros para missões de captura de imagens
 */
public class CaptureParams implements MissionParams {
    public int photoCount;
    public int resolution;

    public CaptureParams() {
    }

    public CaptureParams(int photoCount, int resolution) {
        this.photoCount = photoCount;
        this.resolution = resolution;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(photoCount);
        buffer.putInt(resolution);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        photoCount = buffer.getInt();
        resolution = buffer.getInt();
    }
}
