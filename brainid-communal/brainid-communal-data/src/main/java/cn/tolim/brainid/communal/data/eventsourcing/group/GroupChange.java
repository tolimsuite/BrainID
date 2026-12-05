package cn.tolim.brainid.communal.data.eventsourcing.group;

public record GroupChange(GroupState previous, GroupState updated) {
}