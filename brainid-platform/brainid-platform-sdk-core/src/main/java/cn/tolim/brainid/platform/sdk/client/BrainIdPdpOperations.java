package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckRequest;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationSnapshotResponse;

public interface BrainIdPdpOperations {

    AuthorizationCheckResponse check(
            String accessToken, AuthorizationCheckRequest request);

    AuthorizationSnapshotResponse snapshot(String accessToken);
}
