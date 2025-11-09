package common.parameters;

import java.nio.ByteBuffer;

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
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(sampleCount);
        buffer.putFloat(depthCm);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        sampleCount = buffer.getInt();
        depthCm = buffer.getFloat();
    }
}
