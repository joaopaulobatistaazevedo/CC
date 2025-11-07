package common.payloads;

import java.nio.ByteBuffer;

import common.MessageFormat.MissionTask;
import common.locations.Area;
import common.locations.Coord;
import common.locations.Location;
import common.parameters.CaptureParams;
import common.parameters.MissionParams;
import common.parameters.SampleParams;

public class AssignMissionPayload implements Payload {
    public MissionTask task;
    public int durationSeconds;
    public int updateIntervalSeconds;
    public Location location; // Coord ou Area
    public MissionParams param; // Parâmetros específicos da missão
    public int priority;

    public AssignMissionPayload() {
        this.location = null;
        this.param = null;
        this.priority = 0;
    }

    public AssignMissionPayload(MissionTask task, int durationSeconds, int updateIntervalSeconds,
            Location location, MissionParams param, int priority) {
        this.task = task;
        this.durationSeconds = durationSeconds;
        this.updateIntervalSeconds = updateIntervalSeconds;
        this.location = location;
        this.param = param;
        this.priority = priority;
    }

    @Override
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(task.ordinal());
        buffer.putInt(durationSeconds);
        buffer.putInt(updateIntervalSeconds);
        
        if (location != null)
            location.serialize(buffer);
        
        if (param != null)
            param.serialize(buffer);
        
        buffer.putInt(priority);
        
        System.out.printf("[AssignMissionPayload] Serializado: task=%s, duration=%d, location=%s, param=%s%n",
                task, durationSeconds, location.getClass().getSimpleName(), 
                param != null ? param.getClass().getSimpleName() : "null");
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        task = MissionTask.values()[buffer.getInt()];
        durationSeconds = buffer.getInt();
        updateIntervalSeconds = buffer.getInt();
        
        System.out.printf("[AssignMissionPayload] Desserializando: task=%s, duration=%d, interval=%d, remaining=%d%n",
                task, durationSeconds, updateIntervalSeconds, buffer.remaining());
        
        // Determinar tipo de location baseado na task
        // IMPORTANTE: TASK_MAP_ZONE usa Area, outras tasks usam Coord
        if (task == MissionTask.TASK_MAP_ZONE) {
            location = new Area();
            System.out.println("[AssignMissionPayload] Location tipo: Area (16 bytes)");
        } else {
            location = new Coord();
            System.out.println("[AssignMissionPayload] Location tipo: Coord (8 bytes)");
        }
        
        location.deserialize(buffer);
        System.out.printf("[AssignMissionPayload] Location desserializada, remaining=%d%n", buffer.remaining());
        
        // Determinar tipo de parâmetros baseado na task
        switch (task) {
            case TASK_CAPTURE_IMAGES -> {
                param = new CaptureParams();
                System.out.println("[AssignMissionPayload] Param tipo: CaptureParams (8 bytes)");
            }
            case TASK_COLLECT_SAMPLE -> {
                param = new SampleParams();
                System.out.println("[AssignMissionPayload] Param tipo: SampleParams (8 bytes)");
            }
            default -> {
                param = null;
                System.out.println("[AssignMissionPayload] Param tipo: null");
            }
        }
        
        if (param != null) {
            param.deserialize(buffer);
            System.out.printf("[AssignMissionPayload] Param desserializado, remaining=%d%n", buffer.remaining());
        }
        
        priority = buffer.getInt();
        
        System.out.printf("[AssignMissionPayload] Desserializado com sucesso: priority=%d, remaining=%d%n",
                priority, buffer.remaining());
    }
}