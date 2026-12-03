package cn.tolim.brainid.mgpt.file;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/file/upload")
public class FileUploadController {

    private final FileUploadApplicationService fileUploadApplicationService;

    public FileUploadController(
            FileUploadApplicationService fileUploadApplicationService) {
        this.fileUploadApplicationService = fileUploadApplicationService;
    }

    @PostMapping({"", "/"})
    public ApiEnvelope<String> upload(
            @RequestParam(name = "uploadFile", required = false)
            MultipartFile uploadFile,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                fileUploadApplicationService.upload(uploadFile, currentUser));
    }
}
