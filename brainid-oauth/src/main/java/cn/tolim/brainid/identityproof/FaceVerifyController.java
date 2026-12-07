package cn.tolim.brainid.identityproof;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "人脸识别登录")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/face")
public class FaceVerifyController {

    private final FaceVerificationService faceVerificationService;

    public FaceVerifyController(FaceVerificationService faceVerificationService) {
        this.faceVerificationService = faceVerificationService;
    }

    @Operation(summary = "人脸识别登录", operationId = "signFaceVerify")
    @PostMapping("/verify")
    public IdentityProofViews.FaceVerificationView verify(
            @Valid @RequestBody IdentityProofViews.FaceVerifyRequest request) {
        return faceVerificationService.verify(request);
    }

    @Operation(summary = "连续多帧人脸识别登录", operationId = "signFaceVerifyStream")
    @PostMapping("/verify/stream")
    public IdentityProofViews.FaceStreamVerificationView verifyStream(
            @Valid @RequestBody IdentityProofViews.FaceStreamVerifyRequest request) {
        return faceVerificationService.verifyStream(request);
    }
}