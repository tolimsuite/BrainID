package cn.tolim.brainid.mgpt.permission.data;

import java.util.List;

public record DataPolicyValidateResponse(
        boolean valid,
        List<DataPolicyValidationError> errors) {
}
