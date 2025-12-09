package rover;

import java.util.Random;

import common.Config;
import common.MessageFormat.RoverStatus;
import common.locations.Coord;
import common.payloads.TelemetryPayload;

/**
 * Estado de telemetria do Rover - VERSÃO CORRIGIDA
 * tick() NÃO muda estados automaticamente - apenas atualiza bateria e sensores,
 * exceto transições explícitas relacionadas à recarga:
 *  - SLEEP -> RECHARGING (quando na base e bateria < 95%)
 *  - RECHARGING -> SLEEP (quando na base e bateria >= 100%)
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
    private long lastUpdateTime = System.currentTimeMillis();

    // Constantes de gestão de bateria
    private static final float CONSUMPTION_SLEEP = 50.0f; // W/h - consumo mínimo

    private static final Coord[] CHARGING_STATIONS = buildChargingStationsFromConfig();

    private static Coord[] buildChargingStationsFromConfig() {
        float[][] raw = Config.CHARGING_STATIONS;
        Coord[] result = new Coord[raw.length];
        for (int i = 0; i < raw.length; i++) {
            result[i] = new Coord(raw[i][0], raw[i][1]);
        }
        return result;
    }

    public TelemetryState() {}

    public Coord getPosition() {
        return position;
    }
    
    public float getBattery() {
        return battery;
    }
       
    public synchronized common.MessageFormat.RoverStatus getStatus() {
        return status;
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
        
        updateConsumption(moving);
        updateTemperature(moving);
        lastUpdateTime = System.currentTimeMillis();
    }

    /**
     * tick() atualiza bateria e sensores e trata transições relacionadas à recarga:
     * - SLEEP -> RECHARGING: se estiver na base e bateria < 95%
     * - RECHARGING -> SLEEP: se estiver na base e bateria >= 100%
     */
    public synchronized void tick() {
        long currentTime = System.currentTimeMillis();
        float deltaTimeSeconds = (currentTime - lastUpdateTime) / 1000.0f;
        lastUpdateTime = currentTime;
    
        // Transição automática: SLEEP com bateria baixa → RECHARGING
        if (status == RoverStatus.STATUS_SLEEP && isAtChargingBase() && battery < 95.0f) {
            status = RoverStatus.STATUS_RECHARGING;
            System.out.println("[TelemetryState] 💤→🔌 SLEEP → RECHARGING (bateria < 95%)");
        }
    
        // Atualizar bateria baseado no estado atual
        if (status == RoverStatus.STATUS_RECHARGING) {
            rechargeBattery(deltaTimeSeconds);
        } else {
            consumeBattery(deltaTimeSeconds);
        }

        // Após recarga, se estivermos na base e a bateria chegou a 100%, ir para SLEEP
        if (status == RoverStatus.STATUS_RECHARGING && isAtChargingBase() && battery >= 100.0f) {
            // Garantir bateria exatamente 100%
            battery = 100.0f;
            status = RoverStatus.STATUS_SLEEP;
            System.out.println("[TelemetryState] 🔌→💤 RECHARGING → SLEEP (bateria = 100%)");
        }
    
        // Atualizar ambiente, temperatura, consumo
        updateEnvironment();
        boolean moving = (speed > 0.1f || status == RoverStatus.STATUS_TRAVELING);
        updateConsumption(moving);
        updateTemperature(moving);
    }

    /**
     * Simula consumo de energia baseado em atividade
     */
    private void updateConsumption(boolean moving) {
        if (status == RoverStatus.STATUS_RECHARGING) {
            consumption = 0.0f;
        } else if (status == RoverStatus.STATUS_SLEEP) {
            consumption = CONSUMPTION_SLEEP;  // 50W
        } else if (isAtChargingBase() && status == RoverStatus.STATUS_READY) {
            // READY na base = standby
            consumption = CONSUMPTION_SLEEP * 2.0f;  // 100W
        } else if (moving || status == RoverStatus.STATUS_TRAVELING) {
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
        
        if (status == RoverStatus.STATUS_RECHARGING) {
            targetTemp = Config.TEMPERATURE_IDLE_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_IDLE_MAX - Config.TEMPERATURE_IDLE_MIN);
        } else if (moving || status == RoverStatus.STATUS_TRAVELING) {
            targetTemp = Config.TEMPERATURE_MOVING_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_MOVING_MAX - Config.TEMPERATURE_MOVING_MIN);
        } else if (status == RoverStatus.STATUS_BUSY) {
            targetTemp = Config.TEMPERATURE_MISSION_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_MISSION_MAX - Config.TEMPERATURE_MISSION_MIN);
        } else {
            targetTemp = Config.TEMPERATURE_IDLE_MIN + 
                        random.nextFloat() * (Config.TEMPERATURE_IDLE_MAX - Config.TEMPERATURE_IDLE_MIN);
        }
        
        temperature += (targetTemp - temperature) * Config.TEMPERATURE_CONVERGENCE_RATE;
        temperature += (random.nextFloat() - 0.5f) * Config.TEMPERATURE_NOISE;
        temperature = Math.max(Config.TEMPERATURE_MIN_LIMIT, 
                             Math.min(Config.TEMPERATURE_MAX_LIMIT, temperature));
    }

    /**
     * Simula variações ambientais (Marte)
     */
    private void updateEnvironment() {
        radiation = Config.RADIATION_BASE + 
                   (random.nextFloat() - 0.5f) * Config.RADIATION_VARIATION;
        radiation = Math.max(Config.RADIATION_MIN, Math.min(Config.RADIATION_MAX, radiation));
        
        pressure = Config.PRESSURE_BASE + 
                  (random.nextFloat() - 0.5f) * Config.PRESSURE_VARIATION;
        pressure = Math.max(Config.PRESSURE_MIN, Math.min(Config.PRESSURE_MAX, pressure));
    }

    // ========== SETTERS INDIVIDUAIS ==========
    
    public synchronized void setPosition(Coord position) {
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
     */
    private void consumeBattery(float deltaTimeSeconds) {
        if (battery <= 0) {
            battery = 0;
            return;
        }

        float energyConsumed = consumption * (deltaTimeSeconds / 3600.0f);
        float batteryDrain = (energyConsumed / Config.BATTERY_CAPACITY_WH) * 100.0f;
        battery = Math.max(0, battery - batteryDrain);
    }

    /**
     * Recarrega bateria quando rover está na base
     */
    private void rechargeBattery(float deltaTimeSeconds) {
        if (battery >= 100.0f) {
            battery = 100.0f;
            return;
        }

        float rechargeRate = Config.BATTERY_RECHARGE_RATE_PERCENT_PER_HOUR;
        float recharge = rechargeRate * (deltaTimeSeconds / 3600.0f);
        battery = Math.min(100.0f, battery + recharge);
    }

    /**
     * Método público para forçar recarga (se necessário)
     */
    public synchronized void forceRecharge(float deltaTimeSeconds) {
        rechargeBattery(deltaTimeSeconds);
    }

    /**
     * Calcula distância entre dois pontos
     */
    private float calculateDistance(Coord from, Coord to) {
        float dx = to.x - from.x;
        float dy = to.y - from.y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Encontra a estação de carregamento mais próxima da posição atual
     */
    public synchronized Coord findNearestChargingStation() {
        return findNearestChargingStationFrom(position);
    }

    /**
     * Encontra a estação de carregamento mais próxima de uma posição específica
     */
    private Coord findNearestChargingStationFrom(Coord from) {
        Coord nearest = CHARGING_STATIONS[0];
        float minDistance = calculateDistance(from, nearest);

        for (int i = 1; i < CHARGING_STATIONS.length; i++) {
            float distance = calculateDistance(from, CHARGING_STATIONS[i]);
            if (distance < minDistance) {
                minDistance = distance;
                nearest = CHARGING_STATIONS[i];
            }
        }
        return nearest;
    }

    /**
     * Retorna todas as estações de carregamento
     */
    public static Coord[] getChargingStations() {
        return CHARGING_STATIONS.clone();
    }

    /**
     * Estima bateria necessária para uma viagem
     */
    public synchronized float estimateBatteryForTravel(float distance) {
        float travelTimeSeconds = distance / Config.ROVER_SPEED;
        float avgConsumption = (Config.CONSUMPTION_MOVING_MIN + Config.CONSUMPTION_MOVING_MAX) / 2.0f;
        float energyConsumed = avgConsumption * (travelTimeSeconds / 3600.0f);
        return (energyConsumed / Config.BATTERY_CAPACITY_WH) * 100.0f;
    }

    /**
     * Estima bateria necessária para executar uma missão
     */
    public synchronized float estimateBatteryForMission(int durationSeconds) {
        float avgConsumption = (Config.CONSUMPTION_MISSION_MIN + Config.CONSUMPTION_MISSION_MAX) / 2.0f;
        float energyConsumed = avgConsumption * (durationSeconds / 3600.0f);
        return (energyConsumed / Config.BATTERY_CAPACITY_WH) * 100.0f;
    }

    /**
     * Verifica se tem bateria suficiente para completar uma missão
     * Considera: viagem até missão + execução + retorno à estação mais próxima
     */
    public synchronized boolean hasSufficientBatteryForMission(
            Coord missionLocation, 
            int missionDuration) {
        
        // 1. Encontrar estação mais próxima da posição da missão
        Coord nearestStation = findNearestChargingStationFrom(missionLocation);
        
        // 2. Calcular distância atual -> missão
        float distanceToMission = calculateDistance(position, missionLocation);
        float batteryForTravelToMission = estimateBatteryForTravel(distanceToMission);
        
        // 3. Calcular bateria para executar missão
        float batteryForMission = estimateBatteryForMission(missionDuration);
        
        // 4. Calcular distância missão -> estação mais próxima
        float distanceToBase = calculateDistance(missionLocation, nearestStation);
        float batteryForReturnToBase = estimateBatteryForTravel(distanceToBase);
        
        // 5. Total necessário + margem de segurança (5%)
        float totalNeeded = (batteryForTravelToMission + batteryForMission + batteryForReturnToBase) * 1.05f;
        boolean sufficient = battery >= totalNeeded;
        
        System.out.println("\n[Rover] ════════════════════════════════════════════");
        System.out.println("[Rover] VERIFICAÇÃO DE BATERIA PARA MISSÃO");
        System.out.println("[Rover] ════════════════════════════════════════════");
        System.out.printf("[Rover] Bateria atual: %.1f%%%n", battery);
        System.out.printf("[Rover] Estação de retorno: (%.0f, %.0f)%n", nearestStation.x, nearestStation.y);
        System.out.printf("[Rover] Distância até missão: %.1fm%n", distanceToMission);
        System.out.printf("[Rover]   → Bateria necessária: %.1f%%%n", batteryForTravelToMission);
        System.out.printf("[Rover] Duração da missão: %ds%n", missionDuration);
        System.out.printf("[Rover]   → Bateria necessária: %.1f%%%n", batteryForMission);
        System.out.printf("[Rover] Distância até estação: %.1fm%n", distanceToBase);
        System.out.printf("[Rover]   → Bateria necessária: %.1f%%%n", batteryForReturnToBase);
        System.out.println("[Rover] ────────────────────────────────────────────");
        System.out.printf("[Rover] TOTAL necessário (+ 5%% margem): %.1f%%%n", totalNeeded);
        System.out.printf("[Rover] Resultado: %s%n", sufficient ? "✅ SUFICIENTE" : "❌ INSUFICIENTE");
        System.out.println("[Rover] ════════════════════════════════════════════\n");
        
        return sufficient;
    }

    /**
     * Verifica se o rover está numa estação de carregamento
     */
    public synchronized boolean isAtChargingBase() {
        for (Coord station : CHARGING_STATIONS) {
            float distance = calculateDistance(position, station);
            if (distance <= Config.BASE_PROXIMITY_RADIUS) {
                return true;
            }
        }
        return false;
    }

    /**
     * Converte o estado atual para payload de telemetria
     */
    public synchronized TelemetryPayload toPayload() {
        TelemetryPayload payload = new TelemetryPayload();
        
        payload.position = new Coord(position.x, position.y);
        payload.speed = speed;
        payload.distanceTraveled = distanceTraveled;
        payload.battery = battery;
        payload.consumption = consumption;
        payload.temperature = temperature;
        payload.pressure = pressure;
        payload.radiation = radiation;
        payload.status = status;
        payload.timestamp = System.currentTimeMillis();
        payload.uptime = (System.currentTimeMillis() - bootTime) / 1000;
        
        return payload;
    }
}