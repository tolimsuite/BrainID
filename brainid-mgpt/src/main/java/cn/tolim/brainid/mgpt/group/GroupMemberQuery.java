package cn.tolim.brainid.mgpt.group;

public record GroupMemberQuery(
        String id,
        String groupId,
        String groupName,
        String memberId,
        String memberName,
        String type,
        String username,
        String displayName,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
