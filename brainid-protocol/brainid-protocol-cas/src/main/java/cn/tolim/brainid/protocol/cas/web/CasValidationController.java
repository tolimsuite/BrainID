package cn.tolim.brainid.protocol.cas.web;

import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.service.CasValidationService;
import cn.tolim.brainid.protocol.cas.support.CasXmlResponses;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cas")
public class CasValidationController {

    private static final MediaType XML = MediaType.parseMediaType("application/xml;charset=UTF-8");
    private static final MediaType TEXT = MediaType.parseMediaType("text/plain;charset=UTF-8");
    private static final String NO_STORE = "no-cache, no-store, max-age=0";

    private final CasValidationService validationService;

    public CasValidationController(CasValidationService validationService) {
        this.validationService = validationService;
    }

    @GetMapping("/serviceValidate")
    public ResponseEntity<String> serviceValidate(
            @CasQueryParameter("service") String rawService,
            @CasQueryParameter("ticket") String rawTicket,
            @CasQueryParameter("pgtUrl") String rawPgtUrl) {
        return xml(validationService.validate(rawService, rawTicket, proxyRequested(rawPgtUrl)), false);
    }

    @GetMapping("/p3/serviceValidate")
    public ResponseEntity<String> p3ServiceValidate(
            @CasQueryParameter("service") String rawService,
            @CasQueryParameter("ticket") String rawTicket,
            @CasQueryParameter("pgtUrl") String rawPgtUrl) {
        return xml(validationService.validate(rawService, rawTicket, proxyRequested(rawPgtUrl)), true);
    }

    @GetMapping("/proxyValidate")
    public ResponseEntity<String> proxyValidate(
            @CasQueryParameter("service") String rawService,
            @CasQueryParameter("ticket") String rawTicket,
            @CasQueryParameter("pgtUrl") String rawPgtUrl) {
        return xml(validationService.validate(rawService, rawTicket, proxyRequested(rawPgtUrl)), false);
    }

    @GetMapping("/p3/proxyValidate")
    public ResponseEntity<String> p3ProxyValidate(
            @CasQueryParameter("service") String rawService,
            @CasQueryParameter("ticket") String rawTicket,
            @CasQueryParameter("pgtUrl") String rawPgtUrl) {
        return xml(validationService.validate(rawService, rawTicket, proxyRequested(rawPgtUrl)), true);
    }

    // An empty pgtUrl is the same as none: only a named callback asks for a proxy granting ticket.
    private static boolean proxyRequested(String rawPgtUrl) {
        return rawPgtUrl != null && !rawPgtUrl.isBlank();
    }

    @GetMapping("/validate")
    public ResponseEntity<String> validate(
            @CasQueryParameter("service") String rawService,
            @CasQueryParameter("ticket") String rawTicket) {
        CasValidationResult result = validationService.validate(rawService, rawTicket, false);
        return noStore(ResponseEntity.ok().contentType(TEXT))
                .body(CasXmlResponses.validateResponse(result));
    }

    private static ResponseEntity<String> xml(CasValidationResult result, boolean includeAttributes) {
        return noStore(ResponseEntity.ok().contentType(XML))
                .body(CasXmlResponses.serviceResponse(result, includeAttributes));
    }

    private static ResponseEntity.BodyBuilder noStore(ResponseEntity.BodyBuilder builder) {
        return builder.header(HttpHeaders.CACHE_CONTROL, NO_STORE).header(HttpHeaders.PRAGMA, "no-cache");
    }
}