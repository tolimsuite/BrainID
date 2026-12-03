package cn.tolim.brainid.mgpt.permission.data;

import java.util.List;

public record DataPolicyPageResponse(
        int page,
        int size,
        int total,
        int totalPage,
        long records,
        List<DataPolicyView> rows) {
}
