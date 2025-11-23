package rover;

import java.util.Random;

import common.MessageFormat.RoverStatus;
import common.locations.Coord;
import common.payloads.TelemetryPayload;

/**
 * Estado de telemetria do Rover - simula sensores
 */
public class TelemetryState {
    
    private final Random random = new Random();
    
    // Localização
    private Coord position = new Coord(0, 0);
    
    // Movimento
    private float speed = 0.0f;
    private float distanceTraveled = 0.0f;
    private Coord lastPosition = new Coord(0, 0);
    
    // Energia
    private float battery = 100.0f;
    private float consumption = 20.0f; // Watts em idle
    
    // Temperatura
    private float temperature = 25.0f; // °C
    
    // Ambiente (Marte)
    private float pressure = 0.6f;     // kPa
    private float radiation = 0.08f;   // mSv/h
    
    // Estado
    private RoverStatus status = RoverStatus.STATUS_READY;
    
    // Tempo
    private final long bootTime = System.currentTimeMillis();

    public TelemetryState() {}


    public Coord getPosition() {
        return position;
    }
    
    public float getBattery() {
        return battery;
    }

    /**
     * Atualização completa do estado
     */
    public synchronized void update(Coord position, RoverStatus status, 
                                    float battery, float speed, boolean moving) {
        // Calcular distância percorrida
        if (moving && !this.position.equals(position)) {
            float dx = position.x - this.position.x;
            float dy = position.y - this.position.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy) / 1000.0f; // km
            this.distanceTraveled += distance;
        }
        
        this.position = position;
        this.status = status;
        this.battery = battery;
        this.speed = speed;
        
    }

    /**
     * Simula consumo de energia baseado em atividade
     */
    private void updateConsumption(boolean moving) {
        if (moving) {
            // Movimento consome 80-100W
            consumption = 80.0f + random.nextFloat() * 20.0f;
        } else if (status == RoverStatus.STATUS_BUSY) {
            // Missão ativa consome 50-70W
            consumption = 50.0f + random.nextFloat() * 20.0f;
        } else {
            // Idle consome 20-30W
            consumption = 20.0f + random.nextFloat() * 10.0f;
        }
    }

    /**
     * Simula temperatura baseada em atividade
     */
    private void updateTemperature(boolean moving) {
        float targetTemp;
        
        if (moving) {
            targetTemp = 45.0f + random.nextFloat() * 10.0f; // 45-55°C
        } else if (status == RoverStatus.STATUS_BUSY) {
            targetTemp = 35.0f + random.nextFloat() * 5.0f;  // 35-40°C
        } else {
            targetTemp = 25.0f + random.nextFloat() * 3.0f;  // 25-28°C (idle)
        }
        
        // Convergência gradual para temperatura alvo
        temperature += (targetTemp - temperature) * 0.15f;
        
        // Adicionar ruído
        temperature += (random.nextFloat() - 0.5f) * 2.0f;
        
        // Limitar valores
        temperature = Math.max(20.0f, Math.min(70.0f, temperature));
    }

    /**
     * Simula variações ambientais (Marte)
     */
    private void updateEnvironment() {
        // Radiação varia ligeiramente
        radiation = 0.08f + (random.nextFloat() - 0.5f) * 0.02f;
        radiation = Math.max(0.05f, Math.min(0.12f, radiation));
        
        // Pressão atmosférica estável em Marte (~0.6 kPa)
        pressure = 0.6f + (random.nextFloat() - 0.5f) * 0.05f;
        pressure = Math.max(0.55f, Math.min(0.65f, pressure));
    }

    // ========== SETTERS INDIVIDUAIS ==========
    
    public synchronized void setPosition(Coord position) {
        // Atualizar distância
        if (!this.position.equals(position)) {
            float dx = position.x - this.position.x;
            float dy = position.y - this.position.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy) / 1000.0f;
            this.distanceTraveled += distance;
        }
        this.position = position;
    }

    public synchronized void setStatus(RoverStatus status) {
        this.status = status;
        updateConsumption(false);
        updateTemperature(false);
    }

    public synchronized void setBattery(float battery) {
        this.battery = battery;
    }

    public synchronized void setSpeed(float speed) {
        this.speed = speed;
    }

    public synchronized void setMoving(boolean moving) {
        updateConsumption(moving);
        updateTemperature(moving);
    }

    /**
     * Gera snapshot consistente do estado atual
     */
    public synchronized TelemetryPayload toPayload() {

        boolean moving = (speed > 0.1f);
        // Atualizar ambiente antes de enviar
        updateConsumption(moving);
        updateTemperature(moving);
        updateEnvironment();

        
        TelemetryPayload payload = new TelemetryPayload();
        
        // Localização
        payload.position = new Coord(position.x, position.y);
        
        // Movimento
        payload.speed = speed;
        payload.distanceTraveled = distanceTraveled;
        
        // Energia
        payload.battery = battery;
        payload.consumption = consumption;
        
        // Temperatura
        payload.temperature = temperature;
        
        // Ambiente
        payload.pressure = pressure;
        payload.radiation = radiation;
        
        // Estado
        payload.status = status;
        
        // Tempo
        payload.timestamp = System.currentTimeMillis();
        payload.uptime = (System.currentTimeMillis() - bootTime) / 1000;
        
        return payload;
    }
}