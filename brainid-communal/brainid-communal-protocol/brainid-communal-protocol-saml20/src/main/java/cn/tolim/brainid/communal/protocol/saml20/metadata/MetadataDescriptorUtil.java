package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.crypto.cert.StringUtil;
import org.opensaml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml2.metadata.impl.EntityDescriptorImpl;
import org.opensaml.saml2.metadata.provider.DOMMetadataProvider;
import org.opensaml.saml2.metadata.provider.FilesystemMetadataProvider;
import org.opensaml.saml2.metadata.provider.MetadataProviderException;
import org.opensaml.xml.Configuration;
import org.opensaml.xml.ConfigurationException;
import org.opensaml.xml.XMLObject;
import org.opensaml.xml.io.Unmarshaller;
import org.opensaml.xml.io.UnmarshallerFactory;
import org.opensaml.xml.io.UnmarshallingException;
import org.opensaml.xml.parse.BasicParserPool;
import org.opensaml.xml.parse.XMLParserException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.io.File;
import java.io.InputStream;

public class MetadataDescriptorUtil {
    private static final Logger logger = LoggerFactory.getLogger(MetadataDescriptorUtil.class);

    private static MetadataDescriptorUtil instance = null;

    public MetadataDescriptorUtil() {
        try {
            org.opensaml.DefaultBootstrap.bootstrap();
        } catch (ConfigurationException e) {
            logger.error("Unable to initialize OpenSAML", e);
            throw new IllegalStateException("Unable to initialize OpenSAML", e);
        }
    }

    public static synchronized MetadataDescriptorUtil getInstance() {
        if (instance == null) {
            instance = new MetadataDescriptorUtil();
            logger.debug("getInstance()" + " new ConfigFile instance");
        }
        return instance;
    }

    public EntityDescriptor getEntityDescriptor(File file)
            throws Exception {
        try {
            FilesystemMetadataProvider filesystemMetadataProvider = new FilesystemMetadataProvider(
                    file);
            filesystemMetadataProvider.setRequireValidMetadata(true);
            filesystemMetadataProvider.setParserPool(new BasicParserPool());
            filesystemMetadataProvider.initialize();
            EntityDescriptor entityDescriptor = (EntityDescriptorImpl) filesystemMetadataProvider.getMetadata();
            return entityDescriptor;
        } catch (MetadataProviderException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据文件解析出错", e);
        }

    }

    public EntityDescriptor getEntityDescriptor(InputStream inputStream)
            throws Exception {
        BasicParserPool basicParserPool = new BasicParserPool();
        basicParserPool.setNamespaceAware(true);
        try {
            Document inMetadataDoc = basicParserPool.parse(inputStream);
            Element metadataRoot = inMetadataDoc.getDocumentElement();

            UnmarshallerFactory unmarshallerFactory = Configuration.getUnmarshallerFactory();
            Unmarshaller unmarshaller = unmarshallerFactory.getUnmarshaller(metadataRoot);

            XMLObject xMLObject = unmarshaller.unmarshall(metadataRoot);

            EntityDescriptor entityDescriptor = (EntityDescriptorImpl) xMLObject;
            return entityDescriptor;
        } catch (XMLParserException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据文件解析出错", e);
        } catch (UnmarshallingException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据文件解析出错", e);
        }

    }

    public EntityDescriptor getEntityDescriptor(String strMetadata)
            throws Exception {
        InputStream inputStream = StringUtil.String2InputStream(strMetadata);
        return getEntityDescriptor(inputStream);
    }

    public EntityDescriptor getEntityDescriptor(Element elementMetadata)
            throws Exception {
        try {
            DOMMetadataProvider dOMMetadataProvider = new DOMMetadataProvider(elementMetadata);
            dOMMetadataProvider.setRequireValidMetadata(true);
            dOMMetadataProvider.setParserPool(new BasicParserPool());
            dOMMetadataProvider.initialize();
            EntityDescriptor entityDescriptor = (EntityDescriptorImpl) dOMMetadataProvider.getMetadata();
            return entityDescriptor;
        } catch (MetadataProviderException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据解析出错", e);
        }

    }

}
