package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import jakarta.validation.constraints.NotNull;

public record ApplicationAccessModeRequest(@NotNull AccessMode mode) {
}
