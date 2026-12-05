package cn.tolim.brainid.mgpt.application;

import org.springframework.format.annotation.DateTimeFormat;

import java.util.Date;

public record ApplicationQuery(
        String id,
        Integer sortIndex,
        Integer status,
        String createdBy,
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        Date createdDate,
        String modifiedBy,
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        Date modifiedDate,
        String description,
        String resourceMgt,
        String openapiRight,
        String congressRight,
        String loginDateTime,
        String iconId,
        String appName,
        String loginUrl,
        String category,
        String protocol,
        Integer visible,
        String inducer,
        String vendor,
        String vendorUrl,
        String credential,
        String sharedUsername,
        String systemUserAttr,
        String principal,
        String credentials,
        String logoutUrl,
        Integer logoutType,
        Integer isExtendAttr,
        String extendAttr,
        String userPropertys,
        Integer isSignature,
        Integer isAdapter,
        String adapterId,
        String adapterName,
        String adapter,
        String frequently,
        String instId,
        String instName,
        String orgId,
        Integer pageNumber,
        Integer pageSize,
        String sortKey,
        String sortOrder,
        Integer rows,
        Integer startRow) {
}
