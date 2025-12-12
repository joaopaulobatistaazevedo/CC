package common.locations;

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
    public byte[] serialize() {
        byte[] data = new byte[16];
        byte[] coord1 = p1.serialize();
        byte[] coord2 = p2.serialize();
        System.arraycopy(coord1, 0, data, 0, 8);
        System.arraycopy(coord2, 0, data, 0, 8);
        return data;
    }

    @Override
    public void deserialize(byte[] data) {
        byte[] coord1 = new byte[8];
        byte[] coord2 = new byte[8];
        System.arraycopy(data, 0, coord1, 0, 8);
        System.arraycopy(data, 8, coord2, 0, 8);
        p1.deserialize(coord1);
        p2.deserialize(coord2);
    }

    @Override
    public String toString() {
        return String.format("[(%.2f, %.2f) → (%.2f, %.2f)]", 
                p1.x, p1.y, p2.x, p2.y);
    }
}
