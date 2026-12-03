package cn.tolim.brainid.mgpt.organization;

import org.springframework.web.multipart.MultipartFile;

public record OrganizationImportForm(
        MultipartFile excelFile,
        String updateExist) {
}
