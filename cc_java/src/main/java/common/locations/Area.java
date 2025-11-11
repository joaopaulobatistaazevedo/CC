package common.locations;

import java.nio.ByteBuffer;

// Área retangular usando Coord
public class Area implements Location {
    public Coord p1;
    public Coord p2;

    public Area() {
        p1 = new Coord();
        p2 = new Coord();
    }

    public Area(Coord p1, Coord p2) {
        this.p1 = p1;
        this.p2 = p2;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        p1.serialize(buffer);
        p2.serialize(buffer);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        p1.deserialize(buffer);
        p2.deserialize(buffer);
    }

    @Override
    public String toString() {
        return String.format("[(%.2f, %.2f) → (%.2f, %.2f)]", 
                p1.x, p1.y, p2.x, p2.y);
    }
}
