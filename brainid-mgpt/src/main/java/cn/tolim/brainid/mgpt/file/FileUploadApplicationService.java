package cn.tolim.brainid.mgpt.file;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
public class FileUploadApplicationService {

    private final FileUploadService fileUploadService;

    public FileUploadApplicationService(FileUploadService fileUploadService) {
        this.fileUploadService = fileUploadService;
    }

    public String upload(MultipartFile uploadFile, UserInfo currentUser) {
        if (uploadFile == null || uploadFile.isEmpty()) {
            throw new ValidationException("UPLOAD_FILE_REQUIRED",
                    "uploadFile is required and must not be empty");
        }
        FileUpload fileUpload = new FileUpload();
        fileUpload.setId(fileUpload.generateId());
        fileUpload.setFileName(uploadFile.getOriginalFilename());
        fileUpload.setContentType(uploadFile.getContentType());
        fileUpload.setContentSize(uploadFile.getSize());
        fileUpload.setCreatedBy(currentUser.getUsername());
        try {
            fileUpload.setUploaded(uploadFile.getBytes());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read the uploaded file", exception);
        }
        if (!fileUploadService.insert(fileUpload)) {
            throw new ConflictException("UPLOAD_SAVE_FAILED",
                    "Unable to save the uploaded file");
        }
        return fileUpload.getId();
    }
}
