package cn.tolim.brainid.openapi.identity;

import java.util.Date;

public record GroupView(
        String id,
        String name,
        String code,
        String category,
        boolean active,
        int status,
        Date createdDate) {
}