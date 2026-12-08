package cn.tolim.brainid.protocol.cas.support;

import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public final class CasXmlResponses {

    private static final String NAMESPACE = "http://www.yale.edu/tp/cas";

    public static String serviceResponse(CasValidationResult result, boolean includeAttributes) {
        return switch (result) {
            case CasValidationResult.Success success -> success(success.subject(), includeAttributes);
            case CasValidationResult.Failure failure -> failure(failure.code(), failure.description());
        };
    }

    public static String validateResponse(CasValidationResult result) {
        return switch (result) {
            case CasValidationResult.Success success -> "yes\n" + success.subject().username() + "\n";
            case CasValidationResult.Failure ignored -> "no\n\n";
        };
    }

    private static String success(ProtocolSubject subject, boolean includeAttributes) {
        StringBuilder xml = new StringBuilder(256);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<cas:serviceResponse xmlns:cas=\"").append(NAMESPACE).append("\">");
        xml.append("<cas:authenticationSuccess>");
        xml.append("<cas:user>").append(CasXmlEscaper.escape(subject.username())).append("</cas:user>");
        if (includeAttributes) {
            xml.append("<cas:attributes>");
            appendAttribute(xml, "accountId", Long.toString(subject.accountId()));
            appendAttribute(xml, "tenantId", subject.tenantId());
            appendAttribute(xml, "username", subject.username());
            appendAttribute(xml, "displayName", subject.displayName());
            xml.append("</cas:attributes>");
        }
        xml.append("</cas:authenticationSuccess>");
        xml.append("</cas:serviceResponse>");
        return xml.toString();
    }

    private static String failure(CasErrorCode code, String description) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<cas:serviceResponse xmlns:cas=\"" + NAMESPACE + "\">"
                + "<cas:authenticationFailure code=\"" + code.name() + "\">"
                + CasXmlEscaper.escape(description)
                + "</cas:authenticationFailure></cas:serviceResponse>";
    }

    private static void appendAttribute(StringBuilder xml, String name, String value) {
        xml.append("<cas:").append(name).append('>')
                .append(CasXmlEscaper.escape(value))
                .append("</cas:").append(name).append('>');
    }

    private CasXmlResponses() {
    }
}