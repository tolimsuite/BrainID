package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.IOException;

@Controller
public class FileUploadEndpoint {

    private static Logger _logger = LoggerFactory.getLogger(FileUploadEndpoint.class);

    @Autowired
    FileUploadService fileUploadService;

    @PostMapping({ApiVersion.PREFIX + "/file/upload/"})
    @ResponseBody
    public Message<Object> upload(HttpServletRequest request,
                                  HttpServletResponse response,
                                  @ModelAttribute FileUpload fileUpload,
                                  @CurrentUser UserInfo currentUser) {
        _logger.debug("FileUpload");
        fileUpload.setId(fileUpload.generateId());
        fileUpload.setContentType(fileUpload.getUploadFile().getContentType());
        fileUpload.setFileName(fileUpload.getUploadFile().getOriginalFilename());
        fileUpload.setContentSize(fileUpload.getUploadFile().getSize());
        fileUpload.setCreatedBy(currentUser.getUsername());
        if (null != fileUpload.getUploadFile() && !fileUpload.getUploadFile().isEmpty()) {
            try {
                fileUpload.setUploaded(fileUpload.getUploadFile().getBytes());
                fileUploadService.insert(fileUpload);
                _logger.trace("FileUpload SUCCESS");
            } catch (IOException e) {
                _logger.error("FileUpload IOException", e);
            }
        }
        return new Message<Object>(Message.SUCCESS, (Object) fileUpload.getId());
    }

}
