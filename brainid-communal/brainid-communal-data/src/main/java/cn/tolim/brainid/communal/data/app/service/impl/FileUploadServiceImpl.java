package cn.tolim.brainid.communal.data.app.service.impl;

import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.mapper.FileUploadMapper;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

@Repository
public class FileUploadServiceImpl extends JpaServiceImpl<FileUploadMapper, FileUpload, String> implements FileUploadService {

}
