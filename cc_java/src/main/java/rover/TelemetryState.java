package rover;

import common.MessageFormat.RoverStatus;
import common.locations.Coord;
import common.payloads.TelemetryPayload;

/**
 * Estado de telemetria do Rover.
 * Atualizado pela lógica de missão/movimento e lido pelo TelemetryClient.
 */
public class TelemetryState {

    private Coord position = new Coord(0, 0);
    private RoverStatus status = RoverStatus.STATUS_READY;
    private float battery = 100.0f;
    private float speed = 0.0f;
    private boolean moving = false;

    public TelemetryState() {}

    public synchronized void update(Coord position,
                                    RoverStatus status,
                                    float battery,
                                    float speed,
                                    boolean moving) {
        this.position = position;
        this.status = status;
        this.battery = battery;
        this.speed = speed;
        this.moving = moving;
    }

    public synchronized void setPosition(Coord position) {
        this.position = position;
    }

    public synchronized void setStatus(RoverStatus status) {
        this.status = status;
    }

    public synchronized void setBattery(float battery) {
        this.battery = battery;
    }

    public synchronized void setSpeed(float speed) {
        this.speed = speed;
    }

    public synchronized void setMoving(boolean moving) {
        this.moving = moving;
    }

    /** Snapshot consistente do estado atual. */
    public synchronized TelemetryPayload toPayload() {
        return new TelemetryPayload(
                position,
                status,
                battery,
                speed,
                moving
        );
    }
}
