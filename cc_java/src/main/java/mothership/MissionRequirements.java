package mothership;

import common.MessageFormat.MissionTask;
import common.MessageFormat.RoverCapability;

/**
 * Define os requisitos de capacidades para cada tipo de missão
 */
public class MissionRequirements {

        public final MissionTask task;
        public final RoverCapability[] requiredCaps;

        public MissionRequirements(MissionTask task, RoverCapability[] requiredCaps) {
                this.task = task;
                this.requiredCaps = requiredCaps;
        }

        // Lista estática com todos os requisitos
        public static final MissionRequirements[] ALL = new MissionRequirements[] {
                        new MissionRequirements(MissionTask.TASK_CAPTURE_IMAGES,
                                        new RoverCapability[] { RoverCapability.CAP_CAMERA }),
                        new MissionRequirements(MissionTask.TASK_MAP_ZONE,
                                        new RoverCapability[] { RoverCapability.CAP_CAMERA }),
                        new MissionRequirements(MissionTask.TASK_COLLECT_SAMPLE,
                                        new RoverCapability[] { RoverCapability.CAP_DRILL,
                                                        RoverCapability.CAP_ANALYSIS_UNIT }),
                        new MissionRequirements(MissionTask.TASK_WEATHER_ANALYSIS,
                                        new RoverCapability[] { RoverCapability.CAP_WEATHER_SENSOR })
        };
}
