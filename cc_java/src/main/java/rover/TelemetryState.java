package rover;

import java.util.Random;

import common.Config;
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
    private float battery = Config.BATTERY_INITIAL;
    private float consumption = Config.CONSUMPTION_IDLE_MIN;
    
    // Temperatura
    private float temperature = Config.TEMPERATURE_INITIAL;
    
    // Ambiente (Marte)
    private float pressure = Config.PRESSURE_BASE;
    private float radiation = Config.RADIATION_BASE;
    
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
            consumption = Config.CONSUMPTION_MOVING_MIN + 
                         random.nextFloat() * (Config.CONSUMPTION_MOVING_MAX - Config.CONSUMPTION_MOVING_MIN);
        } else if (status == RoverStatus.STATUS_BUSY) {
            consumption = Config.CONSUMPTION_MISSION_MIN + 
                         random.nextFloat() * (Config.CONSUMPTION_MISSION_MAX - Config.CONSUMPTION_MISSION_MIN);
        } else {
            consumption = Config.CONSUMPTION_IDLE_MIN + 
                         random.nextFloat() * (Config.CONSUMPTION_IDLE_MAX - Config.CONSUMPTION_IDLE_MIN);
        }
    }

    /**
     * Simula temperatura baseada em atividade
     */
    private void updateTemperature(boolean moving) {
        float targetTemp;
        
        if (moving) {
            targetTemp = Config.TEMPERATURE_MOVING_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_MOVING_MAX - Config.TEMPERATURE_MOVING_MIN);
        } else if (status == RoverStatus.STATUS_BUSY) {
            targetTemp = Config.TEMPERATURE_MISSION_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_MISSION_MAX - Config.TEMPERATURE_MISSION_MIN);
        } else {
            targetTemp = Config.TEMPERATURE_IDLE_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_IDLE_MAX - Config.TEMPERATURE_IDLE_MIN);
        }
        
        // Convergência gradual para temperatura alvo
        temperature += (targetTemp - temperature) * Config.TEMPERATURE_CONVERGENCE_RATE;
        
        // Adicionar ruído
        temperature += (random.nextFloat() - 0.5f) * Config.TEMPERATURE_NOISE;
        
        // Limitar valores
        temperature = Math.max(Config.TEMPERATURE_MIN_LIMIT, 
                             Math.min(Config.TEMPERATURE_MAX_LIMIT, temperature));
    }

    /**
     * Simula variações ambientais (Marte)
     */
    private void updateEnvironment() {
        // Radiação varia ligeiramente
        radiation = Config.RADIATION_BASE + 
                   (random.nextFloat() - 0.5f) * Config.RADIATION_VARIATION;
        radiation = Math.max(Config.RADIATION_MIN, Math.min(Config.RADIATION_MAX, radiation));
        
        // Pressão atmosférica estável em Marte
        pressure = Config.PRESSURE_BASE + 
                  (random.nextFloat() - 0.5f) * Config.PRESSURE_VARIATION;
        pressure = Math.max(Config.PRESSURE_MIN, Math.min(Config.PRESSURE_MAX, pressure));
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
     * Consome bateria baseado na atividade atual
     * @param deltaTimeSeconds tempo decorrido desde última atualização (segundos)
     */
    public synchronized void consumeBattery(float deltaTimeSeconds) {
        if (battery <= 0) {
            battery = 0;
            return;
        }

        // Atualizar consumo baseado no estado atual
        boolean moving = (speed > 0.1f);
        updateConsumption(moving);

        // Calcular energia consumida (Wh = Watts × horas)
        // Assumindo capacidade de bateria de 1000Wh (100% = 1000Wh)
        float energyConsumed = consumption * (deltaTimeSeconds / 3600.0f); // Wh
        float batteryDrain = (energyConsumed / Config.BATTERY_CAPACITY_WH) * 100.0f; // %

        battery = Math.max(0, battery - batteryDrain);
    }

    /**
     * Recarrega bateria quando rover está na base
     * @param deltaTimeSeconds tempo decorrido desde última atualização (segundos)
     */
    public synchronized void rechargeBattery(float deltaTimeSeconds) {
        if (battery >= 100.0f) {
            battery = 100.0f;
            return;
        }

        // Taxa de recarga em % por hora
        float rechargeRate = Config.BATTERY_RECHARGE_RATE_PERCENT_PER_HOUR;
        float recharge = rechargeRate * (deltaTimeSeconds / 3600.0f);

        battery = Math.min(100.0f, battery + recharge);
    }

    /**
     * Verifica se rover está na base de recarga
     */
    public synchronized boolean isAtChargingBase() {
        Coord base = new Coord(Config.BASE_CHARGING_X, Config.BASE_CHARGING_Y);
        float dx = position.x - base.x;
        float dy = position.y - base.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        return distance <= Config.BASE_PROXIMITY_RADIUS;
    }

    /**
     * Verifica se bateria está criticamente baixa
     */
    public synchronized boolean isBatteryLow() {
        return battery <= Config.BATTERY_LOW_THRESHOLD;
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