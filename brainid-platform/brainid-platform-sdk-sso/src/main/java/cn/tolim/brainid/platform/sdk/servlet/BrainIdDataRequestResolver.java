package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.model.DataRequest;
import jakarta.servlet.http.HttpServletRequest;

@FunctionalInterface
public interface BrainIdDataRequestResolver {

    DataRequest dataRequest(HttpServletRequest request);
}
