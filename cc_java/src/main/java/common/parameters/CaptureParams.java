package common.parameters;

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
    public byte[] serialize() {
        byte[] data = new byte[8];   // 4 bytes int + 4 bytes float
        writeInt(photoCount, data, 0);
        writeInt(resolution, data, 4);
        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        photoCount = readInt(data, 0);
        resolution = readInt(data, 4);
    }
}
