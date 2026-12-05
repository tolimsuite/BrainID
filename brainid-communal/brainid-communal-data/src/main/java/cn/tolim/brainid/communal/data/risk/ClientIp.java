package cn.tolim.brainid.communal.data.risk;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIp {

    private static final String FORWARDED_HEADER = "X-Forwarded-For";

    private ClientIp() {
    }

    public static String resolve(HttpServletRequest request, boolean trustForwarded) {
        if (trustForwarded) {
            String forwarded = request.getHeader(FORWARDED_HEADER);
            // Only the hop appended by the trusted proxy is trustworthy; a client can prepend
            // arbitrary values, so the left-most entry is never used.
            String nearest = rightmostHop(forwarded);
            if (nearest != null) {
                return nearest;
            }
        }
        return request.getRemoteAddr();
    }

    private static String rightmostHop(String forwarded) {
        if (forwarded == null || forwarded.isBlank()) {
            return null;
        }
        String[] hops = forwarded.split(",");
        for (int index = hops.length - 1; index >= 0; index--) {
            String hop = hops[index].trim();
            if (!hop.isEmpty()) {
                return hop;
            }
        }
        return null;
    }
}