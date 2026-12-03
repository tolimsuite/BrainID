package cn.tolim.brainid.communal.authentication.captcha.endpoint;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import com.google.code.kaptcha.Producer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.awt.image.BufferedImage;

@Tag(name = "验证码模块")
@RestController
public class ImageCaptchaEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(ImageCaptchaEndpoint.class);

    @Autowired
    Producer captchaProducer;

    @Autowired
    MomentaryService momentaryService;

    @Autowired
    AuthTokenService authTokenService;

    @Operation(summary = "图片验证码接口", description = "图片验证码接口", method = "GET")
    @GetMapping(value = {"/captcha"}, produces = {MediaType.APPLICATION_JSON_VALUE})
    public Message<ImageCaptcha> captchaHandleRequest(
            @RequestParam(value = "captcha", required = false, defaultValue = "text") String captchaType,
            @RequestParam(required = false, defaultValue = "state") String state) {
        try {
            String kaptchaText = captchaProducer.createText();
            String kaptchaValue = kaptchaText;
            if ("Arithmetic".equalsIgnoreCase(captchaType)) {
                kaptchaText = kaptchaText.replace("0", "");
                Integer minuend = Integer.valueOf(kaptchaText.substring(0, 1));
                Integer subtrahend = Integer.valueOf(kaptchaText.substring(1, 2));
                if (minuend - subtrahend > 0) {
                    kaptchaValue = (minuend - subtrahend) + "";
                    kaptchaText = minuend + "-" + subtrahend + "=?";
                } else {
                    kaptchaValue = (minuend + subtrahend) + "";
                    kaptchaText = minuend + "+" + subtrahend + "=?";
                }
            }
            String kaptchaKey = "";
            if (StringUtils.isNotBlank(state) && !"state".equalsIgnoreCase(state)) {
                if (!authTokenService.validateJwtToken(state)) {
                    return new Message<>(Message.FAIL, "JwtToken is not Validate  ");
                }
            } else {
                state = authTokenService.genRandomJwt();
            }
            kaptchaKey = authTokenService.resolveJWTID(state);
            _logger.trace("kaptchaKey {} , Captcha Text is {}", kaptchaKey, kaptchaValue);

            momentaryService.put("", kaptchaKey, kaptchaValue);
            BufferedImage bufferedImage = captchaProducer.createImage(kaptchaText);
            String b64Image = Base64Utils.encodeImage(bufferedImage);

            _logger.trace("b64Image {}", b64Image);

            return new Message<>(new ImageCaptcha(state, b64Image));
        } catch (Exception e) {
            _logger.error("captcha Producer Error", e);
        }
        return new Message<>(Message.FAIL);
    }

    public void setCaptchaProducer(Producer captchaProducer) {
        this.captchaProducer = captchaProducer;
    }

}
