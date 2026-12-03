package cn.tolim.brainid.communal.data.app.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

public class ExcelImport extends JpaEntity {

    @JsonIgnore
    protected MultipartFile excelFile;
    @Id
    @Column
    @GeneratedValue
    String id;
    String updateExist;

    InputStream inputStream = null;

    Workbook workbook = null;

    public ExcelImport() {
        super();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUpdateExist() {
        return updateExist;
    }

    public void setUpdateExist(String updateExist) {
        this.updateExist = updateExist;
    }

    public MultipartFile getExcelFile() {
        return excelFile;
    }

    public void setExcelFile(MultipartFile excelFile) {
        this.excelFile = excelFile;
    }

    public boolean isExcelNotEmpty() {
        return excelFile != null && !excelFile.isEmpty();
    }


    public Workbook biuldWorkbook() throws IOException {
        workbook = null;
        if (isExcelNotEmpty()) {
            inputStream = excelFile.getInputStream();
            if (excelFile.getOriginalFilename().toLowerCase().endsWith(".xls")) {
                workbook = new HSSFWorkbook(inputStream);
            } else if (excelFile.getOriginalFilename().toLowerCase().endsWith(".xlsx")) {
                workbook = new XSSFWorkbook(inputStream);
            } else {
                throw new RuntimeException("Excel suffix error.");
            }
        }
        return workbook;
    }

    public void closeWorkbook() {
        IOException closeFailure = null;
        if (inputStream != null) {
            try {
                inputStream.close();
            } catch (IOException e) {
                closeFailure = e;
            }
        }
        if (workbook != null) {
            try {
                workbook.close();
            } catch (IOException e) {
                if (closeFailure == null) {
                    closeFailure = e;
                } else {
                    closeFailure.addSuppressed(e);
                }
            }
        }
        if (closeFailure != null) {
            throw new UncheckedIOException("Failed to close Excel workbook resources", closeFailure);
        }
    }

}
