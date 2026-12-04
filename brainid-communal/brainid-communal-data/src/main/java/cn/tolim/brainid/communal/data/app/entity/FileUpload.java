package cn.tolim.brainid.communal.data.app.entity;


import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;

@Entity
@Table(name = "brainid_file_upload")
public class FileUpload extends JpaEntity {

    @Id
    @Column
    @GeneratedValue
    String id;

    @Column
    byte[] uploaded;

    @JsonIgnore
    MultipartFile uploadFile;

    @Column
    String fileName;

    @Column
    String contentType;

    @Column
    long contentSize;

    @Column
    String createdBy;

    @Column
    Date createdDate;

    @PartitionKey
    @Column
    String instId;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public byte[] getUploaded() {
        return uploaded;
    }

    public void setUploaded(byte[] uploaded) {
        this.uploaded = uploaded;
    }

    public MultipartFile getUploadFile() {
        return uploadFile;
    }

    public void setUploadFile(MultipartFile uploadFile) {
        this.uploadFile = uploadFile;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getContentSize() {
        return contentSize;
    }

    public void setContentSize(long contentSize) {
        this.contentSize = contentSize;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Date getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Date createdDate) {
        this.createdDate = createdDate;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("FileUpload [id=");
        builder.append(id);
        builder.append(", uploadFile=");
        builder.append(uploadFile);
        builder.append(", createdBy=");
        builder.append(this.createdBy);
        builder.append("]");
        return builder.toString();
    }

}
