package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.model.PdpProblem;

public final class BrainIdPdpException extends RuntimeException {

    private final int statusCode;
    private final String code;
    private final PdpProblem problem;

    private BrainIdPdpException(
            int statusCode,
            String code,
            PdpProblem problem,
            String message,
            Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.code = code;
        this.problem = problem;
    }

    public static BrainIdPdpException http(int statusCode, PdpProblem problem) {
        return http(statusCode, problem, null);
    }

    public static BrainIdPdpException http(
            int statusCode, PdpProblem problem, Throwable cause) {
        String code = problem != null
                && problem.code() != null
                && !problem.code().isBlank()
                ? problem.code()
                : "HTTP_" + statusCode;
        return new BrainIdPdpException(
                statusCode,
                code,
                problem,
                "BrainID PDP returned HTTP " + statusCode + " (" + code + ")",
                cause);
    }

    public static BrainIdPdpException transport(String message, Throwable cause) {
        return new BrainIdPdpException(0, "TRANSPORT_ERROR", null, message, cause);
    }

    public static BrainIdPdpException protocol(String message, Throwable cause) {
        return new BrainIdPdpException(0, "PROTOCOL_ERROR", null, message, cause);
    }

    public int statusCode() {
        return statusCode;
    }

    public String code() {
        return code;
    }

    public PdpProblem problem() {
        return problem;
    }

    public boolean isTransportFailure() {
        return "TRANSPORT_ERROR".equals(code);
    }

    public boolean isProtocolFailure() {
        return "PROTOCOL_ERROR".equals(code);
    }

    public boolean isUnauthorized() {
        return statusCode == 401;
    }

    public boolean isForbidden() {
        return statusCode == 403;
    }

    public boolean isServerError() {
        return statusCode >= 500 && statusCode < 600;
    }
}
