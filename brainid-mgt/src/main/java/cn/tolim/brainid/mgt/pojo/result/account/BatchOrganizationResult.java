package cn.tolim.brainid.mgt.pojo.result.account;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "Batch get organization response")
public class BatchOrganizationResult extends OrganizationResult {}
