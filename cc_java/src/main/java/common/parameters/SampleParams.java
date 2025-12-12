package common.parameters;

/**
 * Parâmetros para missões de recolha de amostras
 */
public class SampleParams implements MissionParams {
    public int sampleCount;
    public float depthCm;

    public SampleParams() {
    }

    public SampleParams(int sampleCount, float depthCm) {
        this.sampleCount = sampleCount;
        this.depthCm = depthCm;
    }

    @Override
    public byte[] serialize() {
        byte[] data = new byte[8];   // 4 bytes int + 4 bytes float
        writeInt(sampleCount, data, 0);
        writeFloat(depthCm, data, 4);
        return data;
    }


    @Override
    public void deserialize(byte[] data) {
        sampleCount = readInt(data, 0);
        depthCm = readFloat(data, 4);
    }
}
