package common.payloads;

import java.nio.ByteBuffer;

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
    public void serialize(ByteBuffer buffer) {
        // Localização (8 bytes)
        position.serialize(buffer);
        
        // Movimento (8 bytes)
        buffer.putFloat(speed);
        buffer.putFloat(distanceTraveled);
        
        // Energia (8 bytes)
        buffer.putFloat(battery);
        buffer.putFloat(consumption);
        
        // Temperatura (4 bytes)
        buffer.putFloat(temperature);
        
        // Ambiente (8 bytes)
        buffer.putFloat(pressure);
        buffer.putFloat(radiation);
        
        // Estado (4 bytes)
        buffer.putInt(status.ordinal());
        
        // Tempo (16 bytes)
        buffer.putLong(timestamp);
        buffer.putLong(uptime);
        
        // Total: ~56 bytes (+ tamanho do Coord)
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        // Localização
        position.deserialize(buffer);
        
        // Movimento
        speed = buffer.getFloat();
        distanceTraveled = buffer.getFloat();
        
        // Energia
        battery = buffer.getFloat();
        consumption = buffer.getFloat();
        
        // Temperatura
        temperature = buffer.getFloat();
        
        // Ambiente
        pressure = buffer.getFloat();
        radiation = buffer.getFloat();
        
        // Estado
        status = RoverStatus.values()[buffer.getInt()];
        
        // Tempo
        timestamp = buffer.getLong();
        uptime = buffer.getLong();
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