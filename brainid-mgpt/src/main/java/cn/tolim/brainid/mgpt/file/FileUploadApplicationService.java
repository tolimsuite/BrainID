package cn.tolim.brainid.mgpt.file;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class FileUploadApplicationService {

    static final String XML_CONTENT_TYPE = "application/xml";
    static final String TEXT_XML_CONTENT_TYPE = "text/xml";
    static final String X509_CA_CERT_CONTENT_TYPE = "application/x-x509-ca-cert";
    static final String PKIX_CERT_CONTENT_TYPE = "application/pkix-cert";
    static final String PEM_FILE_CONTENT_TYPE = "application/x-pem-file";

    private static final Set<String> XML_CONTENT_TYPES =
            Set.of(XML_CONTENT_TYPE, TEXT_XML_CONTENT_TYPE);
    private static final Set<String> CERTIFICATE_CONTENT_TYPES =
            Set.of(X509_CA_CERT_CONTENT_TYPE, PKIX_CERT_CONTENT_TYPE, PEM_FILE_CONTENT_TYPE);

    private final FileUploadService fileUploadService;
    private final long maxSizeBytes;
    private final Set<String> allowedContentTypes;

    public FileUploadApplicationService(
            FileUploadService fileUploadService,
            @Value("${brainid.file.upload.max-size:2097152}") long maxSizeBytes,
            @Value("${brainid.file.upload.allowed-types:"
                    + "image/png,image/jpeg,image/gif,image/webp,"
                    + "application/xml,text/xml,"
                    + "application/x-x509-ca-cert,application/pkix-cert,"
                    + "application/x-pem-file}") String allowedTypes) {
        this.fileUploadService = fileUploadService;
        this.maxSizeBytes = maxSizeBytes;
        this.allowedContentTypes = Arrays.stream(allowedTypes.split(","))
                .map(String::trim)
                .filter(type -> !type.isEmpty())
                .map(type -> type.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public String upload(MultipartFile uploadFile, UserInfo currentUser) {
        if (uploadFile == null || uploadFile.isEmpty()) {
            throw new ValidationException("UPLOAD_FILE_REQUIRED",
                    "uploadFile is required and must not be empty");
        }
        if (uploadFile.getSize() > maxSizeBytes) {
            throw new ValidationException("UPLOAD_FILE_TOO_LARGE",
                    "Uploaded files must not exceed " + maxSizeBytes + " bytes");
        }
        String contentType = normalizeContentType(uploadFile.getContentType());
        if (!allowedContentTypes.contains(contentType)) {
            throw new ValidationException("UPLOAD_FILE_TYPE_NOT_ALLOWED",
                    "Only the following file types are allowed: "
                            + String.join(", ", allowedContentTypes));
        }
        byte[] uploaded;
        try {
            uploaded = uploadFile.getBytes();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read the uploaded file", exception);
        }
        validateContent(contentType, uploaded);
        FileUpload fileUpload = new FileUpload();
        fileUpload.setId(fileUpload.generateId());
        fileUpload.setFileName(uploadFile.getOriginalFilename());
        fileUpload.setContentType(contentType);
        fileUpload.setContentSize(uploadFile.getSize());
        fileUpload.setCreatedBy(currentUser.getUsername());
        fileUpload.setInstId(currentUser.getInstId());
        fileUpload.setUploaded(uploaded);
        if (!fileUploadService.insert(fileUpload)) {
            throw new ConflictException("UPLOAD_SAVE_FAILED",
                    "Unable to save the uploaded file");
        }
        return fileUpload.getId();
    }

    private void validateContent(String contentType, byte[] uploaded) {
        if (XML_CONTENT_TYPES.contains(contentType)) {
            validateXml(uploaded);
        } else if (CERTIFICATE_CONTENT_TYPES.contains(contentType)) {
            validateCertificate(uploaded);
        }
    }

    private void validateXml(byte[] uploaded) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.newDocumentBuilder().parse(new ByteArrayInputStream(uploaded));
        } catch (Exception exception) {
            throw new ValidationException("UPLOAD_FILE_CONTENT_INVALID",
                    "Uploaded XML content is not well-formed", exception);
        }
    }

    private void validateCertificate(byte[] uploaded) {
        try {
            X509CertUtils.loadCertFromInputStream(new ByteArrayInputStream(uploaded));
        } catch (Exception exception) {
            throw new ValidationException("UPLOAD_FILE_CONTENT_INVALID",
                    "Uploaded content is not a valid X.509 certificate", exception);
        }
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        return contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }
}
