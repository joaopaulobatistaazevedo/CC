package common.payloads;

import common.MessageFormat.RoverStatus;
import common.locations.Coord;

import java.nio.ByteBuffer;

public class TelemetryPayload implements Payload {
    public Coord position;
    public RoverStatus status;
    public float battery;
    public float speed;
    public boolean moving;

    public TelemetryPayload() {
        this.position = new Coord();
    }

    public TelemetryPayload(Coord position, RoverStatus status, float battery, float speed, boolean moving) {
        this.position = position;
        this.status = status;
        this.battery = battery;
        this.speed = speed;
        this.moving = moving;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        position.serialize(buffer);
        buffer.putInt(status.ordinal());
        buffer.putFloat(battery);
        buffer.putFloat(speed);
        buffer.put(moving ? (byte) 1 : (byte) 0);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        position.deserialize(buffer);
        status = RoverStatus.values()[buffer.getInt()];
        battery = buffer.getFloat();
        speed = buffer.getFloat();
        moving = buffer.get() != 0;
    }

    @Override
    public String toString() {
        return "TelemetryPayload{ \n" +
                "position=" + position +
                ",\n status=" + status +
                ",\n battery=" + battery +
                ",\n speed=" + speed +
                ",\n moving=" + moving +
                "\n}";
    }
}
