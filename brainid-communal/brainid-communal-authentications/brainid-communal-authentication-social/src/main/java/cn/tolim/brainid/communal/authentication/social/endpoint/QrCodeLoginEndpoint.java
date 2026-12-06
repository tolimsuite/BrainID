package cn.tolim.brainid.communal.authentication.social.endpoint;

import cn.tolim.brainid.communal.authentication.social.model.QrCodeViews;
import cn.tolim.brainid.communal.authentication.social.service.QrCodeLoginService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Tag(name = "扫码登录")
@RestController
@RequestMapping("/logon/qrcode")
public class QrCodeLoginEndpoint {

    private final QrCodeLoginService qrCodeLoginService;

    public QrCodeLoginEndpoint(QrCodeLoginService qrCodeLoginService) {
        this.qrCodeLoginService = qrCodeLoginService;
    }

    @Operation(summary = "创建扫码登录票据")
    @PostMapping
    public Message<QrCodeViews.Ticket> create(HttpServletRequest request) {
        return Message.ok(qrCodeLoginService.create(
                WebContext.getInst().getId(),
                WebContext.getContextPath(request, false)));
    }

    @Operation(summary = "扫码登录授权跳转")
    @GetMapping("/scan/{ticket}")
    public void scan(@PathVariable String ticket,
                     HttpServletRequest request,
                     HttpServletResponse response) throws IOException {
        String origin = WebContext.getContextPath(request, false);
        String target = qrCodeLoginService.authorizeUrl(
                ticket, request.getHeader("User-Agent"), origin);
        response.sendRedirect(target == null ? origin + "/login?qr=unavailable" : target);
    }

    @Operation(summary = "轮询扫码登录状态")
    @GetMapping("/status")
    public Message<QrCodeViews.Status> status(@RequestParam String ticket,
                                              @RequestParam String pollToken) {
        return Message.ok(qrCodeLoginService.poll(ticket, pollToken));
    }
}
