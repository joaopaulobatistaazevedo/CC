package common.locations;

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
    public byte[] serialize() {
        byte[] data = new byte[8];

        writeFloat(x, data, 0);
        writeFloat(y, data, 4);

        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        x = readFloat(data, 0);
        y = readFloat(data, 4);
    }

    @Override
    public String toString() {
        // Exibe coordenadas com 2 casas decimais e separadas por vírgula
        return String.format("(%.2f, %.2f)", x, y);
    }
}
