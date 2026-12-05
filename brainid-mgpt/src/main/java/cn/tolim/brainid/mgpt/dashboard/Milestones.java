package cn.tolim.brainid.mgpt.dashboard;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Milestones {

    private Milestones() {
    }

    public static List<Milestone> evaluate(Map<MilestoneKey, Instant> achievementDates) {
        List<Milestone> milestones = new ArrayList<>();
        for (MilestoneKey key : MilestoneKey.values()) {
            Instant achievedAt = achievementDates.get(key);
            milestones.add(new Milestone(key.key(), key.label(),
                    achievedAt != null, achievedAt));
        }
        return List.copyOf(milestones);
    }
}