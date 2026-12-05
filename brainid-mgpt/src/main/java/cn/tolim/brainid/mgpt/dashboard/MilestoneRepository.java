package cn.tolim.brainid.mgpt.dashboard;

import java.time.Instant;
import java.util.Map;

public interface MilestoneRepository {

    Map<MilestoneKey, Instant> achievementDates(String instId);
}