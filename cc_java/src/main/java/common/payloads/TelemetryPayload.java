package common.payloads;

import common.MessageFormat.RoverStatus;
import common.locations.Coord;

public class TelemetryPayload implements Payload {
    
    // === LOCALIZAÇÃO ===
    public Coord position;
    
    // === MOVIMENTO ===
    public float speed;
    public float distanceTraveled;
    
    // === ENERGIA ===
    public float battery;
    public float consumption;      // Consumo de energia (watts)
    
    // === TEMPERATURAS ===
    public float temperature;      // Temperatura interna do rover (°C)
    
    // === AMBIENTE ===
    public float pressure;         // Pressão atmosférica (kPa)
    public float radiation;        // Nível de radiação (mSv/h)
    
    // === ESTADO ===
    public RoverStatus status;
    
    // === TEMPO ===
    public long timestamp;         // Timestamp da leitura
    public long uptime;            // Tempo desde boot (segundos)

    public TelemetryPayload() {
        this.position = new Coord();
        this.speed = 0.0f;
        this.distanceTraveled = 0.0f;
        this.battery = 100.0f;
        this.consumption = 20.0f;
        this.temperature = 25.0f;
        this.pressure = 0.6f;
        this.radiation = 0.08f;
        this.status = RoverStatus.STATUS_READY;
        this.timestamp = System.currentTimeMillis();
        this.uptime = 0L;
    }

    public TelemetryPayload(Coord position, RoverStatus status, float battery, 
                           float speed, boolean moving) {
        this();
        this.position = position;
        this.status = status;
        this.battery = battery;
        this.speed = speed;
    }

    @Override
    public byte[] serialize() {
        // Coord (8 bytes)
        byte[] coordData = position.serialize();

        byte[] data = new byte[56];

        int p = 0;

        // 8 bytes: coordenadas
        System.arraycopy(coordData, 0, data, p, 8);
        p += 8;

        // Movimento (8 bytes)
        writeFloat(speed, data, p);              p += 4;
        writeFloat(distanceTraveled, data, p);   p += 4;

        // Energia (8 bytes)
        writeFloat(battery, data, p);            p += 4;
        writeFloat(consumption, data, p);        p += 4;

        // Temperatura (4 bytes)
        writeFloat(temperature, data, p);        p += 4;

        // Ambiente (8 bytes)
        writeFloat(pressure, data, p);           p += 4;
        writeFloat(radiation, data, p);          p += 4;

        // Estado (4 bytes)
        writeInt(status.ordinal(), data, p);     p += 4;

        // Tempo (16 bytes)
        writeLong(timestamp, data, p);           p += 8;
        writeLong(uptime, data, p);              p += 8;

        return data;
    }


    @Override
    public void deserialize(byte[] data) {
        int p = 0;

        // Coord (8 bytes)
        byte[] coordBytes = new byte[8];
        System.arraycopy(data, p, coordBytes, 0, 8);
        position.deserialize(coordBytes);
        p += 8;

        // Movimento (8 bytes)
        speed = readFloat(data, p);            p += 4;
        distanceTraveled = readFloat(data, p); p += 4;

        // Energia (8 bytes)
        battery = readFloat(data, p);          p += 4;
        consumption = readFloat(data, p);      p += 4;

        // Temperatura (4 bytes)
        temperature = readFloat(data, p);      p += 4;

        // Ambiente (8 bytes)
        pressure = readFloat(data, p);         p += 4;
        radiation = readFloat(data, p);        p += 4;

        // Estado (4 bytes)
        int statusOrdinal = readInt(data, p);        p += 4;
        status = RoverStatus.values()[statusOrdinal];

        // Tempo (16 bytes)
        timestamp = readLong(data, p);          p += 8;
        uptime = readLong(data, p);             p += 8;
    }

    @Override
    public String toString() {
        return String.format(
            "╔═══════════════════════════════════════════╗\n" +
            "║         ROVER TELEMETRY DATA              ║\n" +
            "╠═══════════════════════════════════════════╣\n" +
            "║ Position:     %s\n" +
            "║ Status:       %s\n" +
            "║───────────────────────────────────────────║\n" +
            "║ Movement:     %.2f m/s | %.2f km total\n" +
            "║ Power:        %.1f%% | Consuming %.1fW\n" +
            "║ Temperature:  %.1f°C\n" +
            "║───────────────────────────────────────────║\n" +
            "║ Environment:  %.1f°C | %.2f kPa\n" +
            "║ Radiation:    %.3f mSv/h\n" +
            "║───────────────────────────────────────────║\n" +
            "║ Uptime:       %d seconds\n" +
            "╚═══════════════════════════════════════════╝",
            position,
            status,
            speed, distanceTraveled,
            battery, consumption,
            temperature,
            temperature, pressure,
            radiation,
            uptime
        );
    }
}