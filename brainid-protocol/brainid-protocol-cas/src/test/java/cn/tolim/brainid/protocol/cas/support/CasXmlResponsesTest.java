package cn.tolim.brainid.protocol.cas.support;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import org.junit.jupiter.api.Test;

class CasXmlResponsesTest {

    private static final ProtocolSubject ALICE = new ProtocolSubject(42L, "acme", "alice", "Alice");

    @Test
    void rendersCas20SuccessWithUserOnly() {
        String xml = CasXmlResponses.serviceResponse(new CasValidationResult.Success(ALICE), false);

        assertThat(xml)
                .contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .contains("xmlns:cas=\"http://www.yale.edu/tp/cas\"")
                .contains("<cas:authenticationSuccess><cas:user>alice</cas:user></cas:authenticationSuccess>")
                .doesNotContain("<cas:attributes>");
    }

    @Test
    void rendersCas30SuccessWithAttributes() {
        String xml = CasXmlResponses.serviceResponse(new CasValidationResult.Success(ALICE), true);

        assertThat(xml).contains("<cas:attributes>"
                + "<cas:accountId>42</cas:accountId>"
                + "<cas:tenantId>acme</cas:tenantId>"
                + "<cas:username>alice</cas:username>"
                + "<cas:displayName>Alice</cas:displayName>"
                + "</cas:attributes>");
    }

    @Test
    void escapesUserAndAttributeValues() {
        ProtocolSubject subject = new ProtocolSubject(7L, "ten&ant", "al<ice>", "Alice \"Admin\" & <Ops>");

        String xml = CasXmlResponses.serviceResponse(new CasValidationResult.Success(subject), true);

        assertThat(xml)
                .contains("<cas:user>al&lt;ice&gt;</cas:user>")
                .contains("<cas:tenantId>ten&amp;ant</cas:tenantId>")
                .contains("<cas:displayName>Alice &quot;Admin&quot; &amp; &lt;Ops&gt;</cas:displayName>")
                .doesNotContain("<cas:user>al<ice></cas:user>");
    }

    @Test
    void rendersFailureWithCodeAndEscapedDescription() {
        String xml = CasXmlResponses.serviceResponse(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket <bad> & \"quoted\""), false);

        assertThat(xml)
                .contains("<cas:authenticationFailure code=\"INVALID_TICKET\">")
                .contains("ticket &lt;bad&gt; &amp; &quot;quoted&quot;")
                .doesNotContain("<bad>")
                .doesNotContain("<cas:authenticationSuccess>");
    }

    @Test
    void rendersCas10PlainTextResponses() {
        assertThat(CasXmlResponses.validateResponse(new CasValidationResult.Success(ALICE)))
                .isEqualTo("yes\nalice\n");
        assertThat(CasXmlResponses.validateResponse(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket is not recognized")))
                .isEqualTo("no\n\n");
    }
}