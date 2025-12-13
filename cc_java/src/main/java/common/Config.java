package common;

/**
 * Configuração centralizada do sistema
 * Todas as constantes e valores hard-coded do projeto
 */
public final class Config {
    
    // ==================== REDE ====================
    
    /** Porta UDP da Nave-Mãe para comandos e missões */
    public static final int MOTHERSHIP_UDP_PORT = 5001;
    
    /** Porta TCP da Nave-Mãe para telemetria */
    public static final int MOTHERSHIP_TCP_PORT = 5001;
    
    /** Porta da API REST de observação */
    public static final int API_REST_PORT = 8080;
    
    /** IP padrão da Nave-Mãe (localhost) */
    public static final String MOTHERSHIP_IP = "127.0.0.1";
    
    // ==================== TRANSPORTE UDP ====================
    
    /** Tamanho máximo de pacote UDP */
    public static final int MAX_PACKET_SIZE = 2048;
    
    /** Tamanho mínimo de mensagem válida */
    public static final int MIN_MESSAGE_SIZE = 9;
    
    // ==================== TRANSPORTE TCP ====================
    
    /** Timeout para accept() no servidor TCP (ms) */
    public static final int TCP_ACCEPT_TIMEOUT_MS = 10000;
    
    /** Timeout para leitura de socket TCP (ms) */
    public static final int TCP_READ_TIMEOUT_MS = 30000;
    
    /** Timeout para conexão TCP (ms) */
    public static final int TCP_CONNECT_TIMEOUT_MS = 5000;
    
    /** Tamanho máximo de mensagem TCP */
    public static final int TCP_MAX_MESSAGE_SIZE = 10000;
    
    // ==================== PROTOCOLO ====================
    
    /** Timeout para receber ACK (segundos) */
    public static final int ACK_TIMEOUT_SECONDS = 15;
    
    /** Número máximo de retransmissões */
    public static final int MAX_RETRIES = 10;
    
    /** Sequência inicial de mensagens */
    public static final int INITIAL_SEQUENCE = 1;
    
    // ==================== ROVER ====================
    
    /** Número máximo de capacidades por rover */
    public static final int MAX_CAPABILITIES = 5;
    
    /** Taxa de envio de telemetria (ms) */
    public static final int TELEMETRY_RATE_MS = 1000;
    
    /** Timeout para espera de missão (ms) - 30 segundos */
    public static final long MISSION_TIMEOUT_MS = 30000;
    
    /** Velocidade de movimento do rover (m/s) */
    public static final float ROVER_SPEED = 5.0f;
    
    /** Intervalo de atualização durante movimento (ms) */
    public static final int MOVEMENT_UPDATE_INTERVAL_MS = 100;
    
    /** Percentual de progresso para log (a cada 10%) */
    public static final int PROGRESS_LOG_INTERVAL = 10;
    
    // ==================== TELEMETRIA - BATERIA ====================
    
    /** Bateria inicial (%) */
    public static final float BATTERY_INITIAL = 20.0f;
    
    /** Capacidade da bateria (Watt-hours) */
    public static final float BATTERY_CAPACITY_WH = 1000.0f;
    
    /** Taxa de recarga (% por hora) */
    public static final float BATTERY_RECHARGE_RATE_PERCENT_PER_HOUR = 25000.0f;
    
    /** Consumo em idle (Watts) */
    public static final float CONSUMPTION_IDLE_MIN = 6000.0f;
    public static final float CONSUMPTION_IDLE_MAX = 8000.0f;
    
    /** Consumo em missão (Watts) */
    public static final float CONSUMPTION_MISSION_MIN = 9000.0f;
    public static final float CONSUMPTION_MISSION_MAX = 11000.0f;
    
    /** Consumo em movimento (Watts) */
    public static final float CONSUMPTION_MOVING_MIN = 10000.0f;
    public static final float CONSUMPTION_MOVING_MAX = 12000.0f;
    
    // ==================== TELEMETRIA - TEMPERATURA ====================
    
    /** Temperatura inicial (°C) */
    public static final float TEMPERATURE_INITIAL = 25.0f;
    
    /** Temperatura em idle (°C) */
    public static final float TEMPERATURE_IDLE_MIN = 25.0f;
    public static final float TEMPERATURE_IDLE_MAX = 28.0f;
    
    /** Temperatura em missão (°C) */
    public static final float TEMPERATURE_MISSION_MIN = 35.0f;
    public static final float TEMPERATURE_MISSION_MAX = 40.0f;
    
    /** Temperatura em movimento (°C) */
    public static final float TEMPERATURE_MOVING_MIN = 45.0f;
    public static final float TEMPERATURE_MOVING_MAX = 55.0f;
    
    /** Limites de temperatura (°C) */
    public static final float TEMPERATURE_MIN_LIMIT = 20.0f;
    public static final float TEMPERATURE_MAX_LIMIT = 70.0f;
    
    /** Taxa de convergência para temperatura alvo */
    public static final float TEMPERATURE_CONVERGENCE_RATE = 0.15f;
    
    /** Ruído de temperatura (±°C) */
    public static final float TEMPERATURE_NOISE = 2.0f;
    
    // ==================== TELEMETRIA - AMBIENTE (MARTE) ====================
    
    /** Pressão atmosférica base (kPa) */
    public static final float PRESSURE_BASE = 0.6f;
    public static final float PRESSURE_MIN = 0.55f;
    public static final float PRESSURE_MAX = 0.65f;
    public static final float PRESSURE_VARIATION = 0.05f;
    
    /** Radiação base (mSv/h) */
    public static final float RADIATION_BASE = 0.08f;
    public static final float RADIATION_MIN = 0.05f;
    public static final float RADIATION_MAX = 0.12f;
    public static final float RADIATION_VARIATION = 0.02f;
    
    // ==================== ESTAÇÕES DE CARREGAMENTO ====================
    
    /** Raio de proximidade para considerar rover "na base" (metros) */
    public static final float BASE_PROXIMITY_RADIUS = 0.2f;
    
    /** Coordenadas das estações de carregamento (x, y) */
    public static final float[][] CHARGING_STATIONS = {
        {0.0f, 0.0f},      // Base principal
        {500.0f, 500.0f},  // Estação nordeste
        {-250.0f, 300.0f}, // Estação noroeste
        {200.0f, -200.0f}  // Estação sudeste
    };
    
    // ==================== MOTHERSHIP ====================
    
    /** Número máximo de rovers registados */
    public static final int MAX_ROVERS = 10;
    
    /** Intervalo de heartbeat (ms) - comentado, não usado atualmente */
    // public static final int HEARTBEAT_INTERVAL_MS = 3000;
    
    /** Timeout para join de threads (ms) */
    public static final int THREAD_JOIN_TIMEOUT_MS = 2000;
    
    /** Buffer de alocação para serialização de telemetria */
    public static final int TELEMETRY_BUFFER_SIZE = 128;
    
    // ==================== MISSÕES ====================
    
    /** Número de missões padrão inicializadas */
    public static final int DEFAULT_MISSIONS_COUNT = 5;
    
    // Missão 1: Captura de imagens
    public static final int MISSION_1_ID = 1;
    public static final int MISSION_1_DURATION = 30;
    public static final int MISSION_1_UPDATE_INTERVAL = 10;
    public static final int MISSION_1_COORD_X = 50;
    public static final int MISSION_1_COORD_Y = 30;
    public static final int MISSION_1_PHOTO_COUNT = 5;
    public static final int MISSION_1_RESOLUTION = 1080;
    public static final int MISSION_1_PRIORITY = 1;
    
    // Missão 2: Mapeamento de zona
    public static final int MISSION_2_ID = 2;
    public static final int MISSION_2_DURATION = 40;
    public static final int MISSION_2_UPDATE_INTERVAL = 10;
    public static final int MISSION_2_AREA_X1 = 100;
    public static final int MISSION_2_AREA_Y1 = 50;
    public static final int MISSION_2_AREA_X2 = 120;
    public static final int MISSION_2_AREA_Y2 = 70;
    public static final int MISSION_2_PRIORITY = 2;
    
    // Missão 3: Coleta de amostras
    public static final int MISSION_3_ID = 3;
    public static final int MISSION_3_DURATION = 20;
    public static final int MISSION_3_UPDATE_INTERVAL = 10;
    public static final int MISSION_3_COORD_X = 75;
    public static final int MISSION_3_COORD_Y = 25;
    public static final int MISSION_3_SAMPLE_COUNT = 3;
    public static final float MISSION_3_SAMPLE_DEPTH = 10.0f;
    public static final int MISSION_3_PRIORITY = 3;
    
    // Missão 4: Mapeamento de zona
    public static final int MISSION_4_ID = 4;
    public static final int MISSION_4_DURATION = 30;
    public static final int MISSION_4_UPDATE_INTERVAL = 5;
    public static final int MISSION_4_AREA_X1 = 130;
    public static final int MISSION_4_AREA_Y1 = 60;
    public static final int MISSION_4_AREA_X2 = 160;
    public static final int MISSION_4_AREA_Y2 = 90;
    public static final int MISSION_4_PRIORITY = 0;
    
    // Missão 5: Captura de imagens
    public static final int MISSION_5_ID = 5;
    public static final int MISSION_5_DURATION = 10;
    public static final int MISSION_5_UPDATE_INTERVAL = 3;
    public static final int MISSION_5_COORD_X = 95;
    public static final int MISSION_5_COORD_Y = 45;
    public static final int MISSION_5_PHOTO_COUNT = 3;
    public static final int MISSION_5_RESOLUTION = 720;
    public static final int MISSION_5_PRIORITY = 1;
    
    // ==================== CONSTRUTOR PRIVADO ====================
    
    private Config() {
        // Classe utilitária - não deve ser instanciada
        throw new AssertionError("Config class cannot be instantiated");
    }
}