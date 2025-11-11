package common.locations;

import java.nio.ByteBuffer;

public class Coord implements Location {
    public float x;
    public float y;

    public Coord() {
        this.x = 0;
        this.y = 0;
    }

    public Coord(float x, float y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putFloat(x);
        buffer.putFloat(y);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        x = buffer.getFloat();
        y = buffer.getFloat();
    }

    @Override
    public String toString() {
        // Exibe coordenadas com 2 casas decimais e separadas por vírgula
        return String.format("(%.2f, %.2f)", x, y);
    }
}
