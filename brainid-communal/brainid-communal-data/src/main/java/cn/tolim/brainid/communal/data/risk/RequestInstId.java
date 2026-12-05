package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class RequestInstId {

    private RequestInstId() {
    }

    // Filters run before the MVC argument resolution, so the session binding is the only scope source.
    public static String resolve(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object currentInst = session.getAttribute(WebConstants.CURRENT_INST);
        if (currentInst instanceof Institutions institutions) {
            return institutions.getId();
        }
        return null;
    }
}