package common.payloads;

import common.message.MissionTask;
import common.locations.Area;
import common.locations.Coord;
import common.locations.Location;
import common.parameters.CaptureParams;
import common.parameters.MissionParams;
import common.parameters.SampleParams;

/**
 * Payload para atribuição de missão a um rover.
 */
public class AssignMissionPayload implements Payload {
    public int missionId;
    public int durationSeconds;
    public int updateIntervalSeconds;
    public MissionTask task;
    public Location location;       // 8 ou 16 bytes
    public MissionParams param;     // 8 bytes
    public int priority;

    public AssignMissionPayload() {
        this.location = null;
        this.param = null;
        this.priority = 0;
    }

    public AssignMissionPayload(int missionId, MissionTask task, int durationSeconds, int updateIntervalSeconds,
                                Location location, MissionParams param, int priority) {

        this.missionId = missionId;
        this.task = task;
        this.durationSeconds = durationSeconds;
        this.updateIntervalSeconds = updateIntervalSeconds;
        this.location = location;
        this.param = param;
        this.priority = priority;
    }

    @Override
    public byte[] serialize() {
        byte[] locationBytes  = location.serialize(); // 8 ou 16 bytes
        int size = 28 + locationBytes.length; // 20 + 8 parametros + 8/16 location


        byte[] data = new byte[size];
        int p = 0; // posição de escrita

        writeInt(missionId, data, p);               p += 4;
        writeInt(task.getCode(), data, p);          p += 4;
        writeInt(durationSeconds, data, p);         p += 4;
        writeInt(updateIntervalSeconds, data, p);   p += 4;

        writeInt(priority, data, p);                p += 4;

        if (param != null) {
            byte[] parameterBytes = param.serialize(); // 8 bytes
            System.arraycopy(parameterBytes, 0, data, p, 8);
        } else {
            // Preencher com 0's se não houver parâmetros
            for (int i = 0; i < 8; i++) {
                data[p + i] = 0;
            }
        }
        p += 8;

        // Cópia da location para o array principal
        System.arraycopy(locationBytes, 0, data, p, locationBytes.length);

        return data;
    }


    @Override
    public void deserialize(byte[] data) {
        int p = 0;

        // 1) ints fixos
        missionId = readInt(data, p); p += 4;
        int taskOrdinal = readInt(data, p); p += 4;
        task = MissionTask.fromCode(taskOrdinal);

        durationSeconds = readInt(data, p); p += 4;
        updateIntervalSeconds = readInt(data, p); p += 4;
        priority = readInt(data, p); p += 4;

        // 2) ler SEMPRE os 8 bytes de parâmetros
        if (p + 8 > data.length) {
            throw new IllegalArgumentException("Not enough data for MissionParams");
        }
        byte[] paramBytes = new byte[8];
        System.arraycopy(data, p, paramBytes, 0, 8);
        p += 8;

        // 3) instanciar e desserializar param conforme o task
        switch (task) {
            case TASK_CAPTURE_IMAGES -> {
                param = new CaptureParams();
                param.deserialize(paramBytes);
            }
            case TASK_COLLECT_SAMPLE -> {
                param = new SampleParams();
                param.deserialize(paramBytes);
            }
            default -> {
                // não usa parâmetros, mas os 8 bytes já foram consumidos
                param = null;
            }
        }

        // 4) instanciar o tipo correto de location e ler os bytes
        int locationSize;
        if (task == MissionTask.TASK_MAP_ZONE) {
            location = new Area();
            locationSize = 16;
        } else {
            location = new Coord();
            locationSize = 8;
        }

        if (p + locationSize > data.length) {
            throw new IllegalArgumentException("Not enough data for Location");
        }
        System.out.println("Location size: " + locationSize);

        byte[] locationBytes = new byte[locationSize];
        System.arraycopy(data, p, locationBytes, 0, locationSize);
        p += locationSize;

        location.deserialize(locationBytes);
    }
}