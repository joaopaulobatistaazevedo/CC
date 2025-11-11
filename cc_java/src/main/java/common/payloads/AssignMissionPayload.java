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
    public int missionId;
    public MissionTask task;
    public int durationSeconds;
    public int updateIntervalSeconds;
    public Location location;
    public MissionParams param;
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
    public void serialize(ByteBuffer buffer) {
        buffer.putInt(missionId);
        buffer.putInt(task.ordinal());
        buffer.putInt(durationSeconds);
        buffer.putInt(updateIntervalSeconds);
        
        if (location != null)
            location.serialize(buffer);
        
        if (param != null)
            param.serialize(buffer);
        
        buffer.putInt(priority);
    }

    @Override
    public void deserialize(ByteBuffer buffer) {
        this.missionId = buffer.getInt();
        task = MissionTask.values()[buffer.getInt()];
        durationSeconds = buffer.getInt();
        updateIntervalSeconds = buffer.getInt();
        
        // Determinar tipo de location
        if (task == MissionTask.TASK_MAP_ZONE) {
            location = new Area();
        } else {
            location = new Coord();
        }
        
        location.deserialize(buffer);
        
        // Determinar tipo de parâmetros
        switch (task) {
            case TASK_CAPTURE_IMAGES -> param = new CaptureParams();
            case TASK_COLLECT_SAMPLE -> param = new SampleParams();
            default -> param = null;
        }
        
        if (param != null) {
            param.deserialize(buffer);
        }
        
        priority = buffer.getInt();
    }
}