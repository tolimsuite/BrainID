package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.crypto.cert.StringUtil;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.xml.XMLParserException;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.Unmarshaller;
import org.opensaml.core.xml.io.UnmarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public class MetadataDescriptorUtil {
    private static final Logger logger = LoggerFactory.getLogger(MetadataDescriptorUtil.class);

    private static MetadataDescriptorUtil instance = null;

    public MetadataDescriptorUtil() {
        SamlBootstrap.initialize();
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
        try (InputStream inputStream = new FileInputStream(file)) {
            return getEntityDescriptor(inputStream);
        } catch (IOException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据文件解析出错", e);
        }
    }

    public EntityDescriptor getEntityDescriptor(InputStream inputStream)
            throws Exception {
        try {
            XMLObject xmlObject = XMLObjectSupport.unmarshallFromInputStream(
                    XMLObjectProviderRegistrySupport.getParserPool(), inputStream);
            return requireEntityDescriptor(xmlObject);
        } catch (XMLParserException | UnmarshallingException e) {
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
            Unmarshaller unmarshaller = XMLObjectProviderRegistrySupport.getUnmarshallerFactory()
                    .getUnmarshaller(elementMetadata);
            if (unmarshaller == null) {
                throw new Exception("Metadata root element is not supported");
            }
            return requireEntityDescriptor(unmarshaller.unmarshall(elementMetadata));
        } catch (UnmarshallingException e) {
            logger.error("元数据解析出错", e);
            throw new Exception("元数据解析出错", e);
        }

    }

    private static EntityDescriptor requireEntityDescriptor(XMLObject xmlObject) throws Exception {
        if (!(xmlObject instanceof EntityDescriptor entityDescriptor)) {
            throw new Exception("Metadata root element is not an entity descriptor");
        }
        return entityDescriptor;
    }

}