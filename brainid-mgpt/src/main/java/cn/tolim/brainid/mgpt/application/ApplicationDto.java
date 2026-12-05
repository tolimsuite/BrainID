package cn.tolim.brainid.mgpt.application;

import jakarta.validation.constraints.NotBlank;

import java.util.Date;

public record ApplicationDto(
        @NotBlank
        String id,
        int sortIndex,
        Integer status,
        String createdBy,
        Date createdDate,
        String modifiedBy,
        Date modifiedDate,
        String description,
        String resourceMgt,
        String openapiRight,
        String congressRight,
        String loginDateTime,
        String iconId,
        @NotBlank
        String appName,
        String loginUrl,
        String category,
        @NotBlank
        String protocol,
        String secret,
        byte[] icon,
        String iconBase64,
        int visible,
        String inducer,
        String vendor,
        String vendorUrl,
        String credential,
        String sharedUsername,
        String sharedPassword,
        String systemUserAttr,
        String principal,
        String credentials,
        String logoutUrl,
        int logoutType,
        int isExtendAttr,
        String extendAttr,
        String userPropertys,
        int isSignature,
        int isAdapter,
        String adapterId,
        String adapterName,
        String adapter,
        String frequently,
        String instId,
        String instName,
        String orgId) {
}
