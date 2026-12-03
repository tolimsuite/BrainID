package cn.tolim.brainid.mgpt.identity;

import org.springframework.web.multipart.MultipartFile;

public record UserImportForm(
        MultipartFile excelFile,
        String updateExist) {
}
