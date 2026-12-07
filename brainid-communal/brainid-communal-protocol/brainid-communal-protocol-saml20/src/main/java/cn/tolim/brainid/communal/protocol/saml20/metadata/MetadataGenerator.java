package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.xml.SerializeSupport;
import net.shibboleth.shared.xml.impl.BasicParserPool;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.Marshaller;
import org.opensaml.core.xml.io.Unmarshaller;
import org.opensaml.core.xml.io.UnmarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.Company;
import org.opensaml.saml.saml2.metadata.ContactPerson;
import org.opensaml.saml.saml2.metadata.ContactPersonTypeEnumeration;
import org.opensaml.saml.saml2.metadata.EmailAddress;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.GivenName;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml.saml2.metadata.ManageNameIDService;
import org.opensaml.saml.saml2.metadata.NameIDFormat;
import org.opensaml.saml.saml2.metadata.Organization;
import org.opensaml.saml.saml2.metadata.OrganizationDisplayName;
import org.opensaml.saml.saml2.metadata.OrganizationName;
import org.opensaml.saml.saml2.metadata.OrganizationURL;
import org.opensaml.saml.saml2.metadata.RoleDescriptor;
import org.opensaml.saml.saml2.metadata.SingleLogoutService;
import org.opensaml.saml.saml2.metadata.SingleSignOnService;
import org.opensaml.saml.saml2.metadata.SurName;
import org.opensaml.saml.saml2.metadata.TelephoneNumber;
import org.opensaml.saml.saml2.metadata.impl.CompanyBuilder;
import org.opensaml.saml.saml2.metadata.impl.EmailAddressBuilder;
import org.opensaml.saml.saml2.metadata.impl.EntityDescriptorBuilder;
import org.opensaml.saml.saml2.metadata.impl.GivenNameBuilder;
import org.opensaml.saml.saml2.metadata.impl.KeyDescriptorBuilder;
import org.opensaml.saml.saml2.metadata.impl.ManageNameIDServiceBuilder;
import org.opensaml.saml.saml2.metadata.impl.NameIDFormatBuilder;
import org.opensaml.saml.saml2.metadata.impl.OrganizationBuilder;
import org.opensaml.saml.saml2.metadata.impl.OrganizationDisplayNameBuilder;
import org.opensaml.saml.saml2.metadata.impl.OrganizationNameBuilder;
import org.opensaml.saml.saml2.metadata.impl.OrganizationURLBuilder;
import org.opensaml.saml.saml2.metadata.impl.SurNameBuilder;
import org.opensaml.saml.saml2.metadata.impl.TelephoneNumberBuilder;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.UsageType;
import org.opensaml.xmlsec.keyinfo.KeyInfoGenerator;
import org.opensaml.xmlsec.keyinfo.impl.X509KeyInfoGeneratorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

public class MetadataGenerator {
    private static final Logger logger = LoggerFactory.getLogger(MetadataGenerator.class);

    protected static BasicParserPool parser;

    public MetadataGenerator() {
        SamlBootstrap.initialize();
        try {
            if (parser == null) {
                BasicParserPool samlParser = new BasicParserPool();
                samlParser.setNamespaceAware(true);
                samlParser.initialize();
                parser = samlParser;
            }
        } catch (ComponentInitializationException e) {
            logger.error("Unable to initialize SAML metadata generator", e);
            throw new IllegalStateException("Unable to initialize SAML metadata generator", e);
        }
    }

    public static XMLObject buildXMLObject(QName objectQName) {
        XMLObject xmlObject = XMLObjectSupport.buildXMLObject(objectQName);
        if (xmlObject == null) {
            throw new IllegalStateException("Unable to locate XML builder for " + objectQName);
        }
        return xmlObject;
    }

    public static XMLObject unmarshallElement(Document doc) {
        try {
            Element samlElement = doc.getDocumentElement();

            Unmarshaller unmarshaller = XMLObjectProviderRegistrySupport.getUnmarshallerFactory()
                    .getUnmarshaller(samlElement);
            if (unmarshaller == null) {
                throw new IllegalStateException(
                        "Unable to retrieve unmarshaller for element " + samlElement.getTagName());
            }

            return unmarshaller.unmarshall(samlElement);
        } catch (UnmarshallingException e) {
            logger.error("Unmarshalling failed when parsing doc : ", e);
            throw new IllegalStateException("Unable to unmarshal SAML metadata document", e);
        }
    }

    public static Element marshallerElement(XMLObject xmlObject) {
        Marshaller marshaller = XMLObjectProviderRegistrySupport.getMarshallerFactory()
                .getMarshaller(xmlObject);
        if (marshaller == null) {
            throw new IllegalStateException(
                    "Unable to locate marshaller for " + xmlObject.getElementQName());
        }

        try {
            Element generatedDOM = marshaller.marshall(xmlObject, parser.newDocument());
            if (logger.isDebugEnabled()) {
                logger.debug("Marshalled DOM was " + SerializeSupport.nodeToString(generatedDOM));
            }
            return generatedDOM;
        } catch (Exception e) {
            logger.error("Marshalling failed with the following error:", e);
            throw new IllegalStateException(
                    "Unable to marshal XML object " + xmlObject.getElementQName(), e);
        }
    }

    public IDPSSODescriptor buildIDPSSODescriptor() {
        IDPSSODescriptor idpSSODescriptor = (IDPSSODescriptor) buildXMLObject(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
        idpSSODescriptor.addSupportedProtocol(SAMLConstants.SAML20P_NS);
        return idpSSODescriptor;
    }

    public EntityDescriptor buildEntityDescriptor(String entityId, RoleDescriptor roleDescriptor) {
        EntityDescriptor entityDescriptor = new EntityDescriptorBuilder().buildObject();
        entityDescriptor.setEntityID(entityId);
        entityDescriptor.getRoleDescriptors().add(roleDescriptor);

        return entityDescriptor;
    }

    public Document marshallerMetadata(EntityDescriptor entityDescriptor) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

            DocumentBuilder documentBuilder = factory.newDocumentBuilder();

            Document document = documentBuilder.newDocument();

            Marshaller marshaller = XMLObjectProviderRegistrySupport.getMarshallerFactory()
                    .getMarshaller(entityDescriptor);
            if (marshaller == null) {
                throw new IllegalStateException(
                        "Unable to locate marshaller for " + entityDescriptor.getElementQName());
            }
            marshaller.marshall(entityDescriptor, document);
            return document;
        } catch (Exception e) {
            logger.error("Unable to marshal SAML entity descriptor", e);
            throw new IllegalStateException("Unable to marshal SAML entity descriptor", e);
        }
    }

    public ManageNameIDService getManageNameIDService(String url) {
        ManageNameIDService manageNameIDService = new ManageNameIDServiceBuilder().buildObject();
        manageNameIDService.setLocation(url);
        manageNameIDService.setBinding(SAMLConstants.SAML2_POST_BINDING_URI);
        return manageNameIDService;
    }

    public Organization getOrganization(String name, String displayName, String url) {
        Organization organization = new OrganizationBuilder().buildObject();

        OrganizationName organizationName = new OrganizationNameBuilder().buildObject();
        organizationName.setValue(name);
        organization.getOrganizationNames().add(organizationName);

        OrganizationDisplayName organizationDisplayName = new OrganizationDisplayNameBuilder().buildObject();
        organizationDisplayName.setValue(displayName);
        organization.getDisplayNames().add(organizationDisplayName);

        OrganizationURL organizationURL = new OrganizationURLBuilder().buildObject();
        organizationURL.setURI(url);
        organization.getURLs().add(organizationURL);

        return organization;
    }

    public ContactPerson getContactPerson(String companyName, String givenName, String surName, String emailAddress, String telephoneNumber, ContactPersonTypeEnumeration contactPersonType) {
        ContactPerson contactPerson = (ContactPerson) buildXMLObject(ContactPerson.DEFAULT_ELEMENT_NAME);

        contactPerson.setType(contactPersonType);

        Company company = new CompanyBuilder().buildObject();
        company.setValue(companyName);
        contactPerson.setCompany(company);

        GivenName contactPersonGivenName = (new GivenNameBuilder()).buildObject();
        contactPersonGivenName.setValue(givenName);
        contactPerson.setGivenName(contactPersonGivenName);

        SurName contactPersonSurName = new SurNameBuilder().buildObject();
        contactPersonSurName.setValue(surName);
        contactPerson.setSurName(contactPersonSurName);

        EmailAddress contactPersonEmailAddress = (new EmailAddressBuilder()).buildObject();
        contactPersonEmailAddress.setURI(emailAddress);
        contactPerson.getEmailAddresses().add(contactPersonEmailAddress);

        TelephoneNumber contactPersonTelephoneNumber = (new TelephoneNumberBuilder()).buildObject();
        contactPersonTelephoneNumber.setValue(telephoneNumber);
        contactPerson.getTelephoneNumbers().add(contactPersonTelephoneNumber);

        return contactPerson;
    }

    public SingleSignOnService getSingleSignOnService(String location, String binding) {
        SingleSignOnService singleSignOnService = (SingleSignOnService) buildXMLObject(SingleSignOnService.DEFAULT_ELEMENT_NAME);
        if (binding == null) {
            binding = SAMLConstants.SAML2_POST_BINDING_URI;
        }
        singleSignOnService.setBinding(binding);
        singleSignOnService.setLocation(location);

        return singleSignOnService;
    }

    public SingleLogoutService getSingleLogoutService(String location, String binding) {
        SingleLogoutService singleLogoutService = (SingleLogoutService) buildXMLObject(SingleLogoutService.DEFAULT_ELEMENT_NAME);
        if (binding == null) {
            binding = SAMLConstants.SAML2_REDIRECT_BINDING_URI;
        }
        singleLogoutService.setBinding(binding);
        singleLogoutService.setLocation(location);
        return singleLogoutService;
    }

    public NameIDFormat generateNameIDFormat(String nameIDType) {
        NameIDFormat nameIDFormat = new NameIDFormatBuilder().buildObject();
        nameIDFormat.setURI(nameIDType);
        return nameIDFormat;
    }

    public KeyInfoGenerator getKeyInfoGenerator() {
        X509KeyInfoGeneratorFactory keyInfoGeneratorFactory = new X509KeyInfoGeneratorFactory();
        keyInfoGeneratorFactory.setEmitEntityCertificate(true);
        KeyInfoGenerator keyInfoGenerator = keyInfoGeneratorFactory.newInstance();
        return keyInfoGenerator;
    }

    public KeyDescriptor generateSignKeyDescriptor(Credential signingCredential) {
        KeyDescriptor signKeyDescriptor = new KeyDescriptorBuilder().buildObject();

        signKeyDescriptor.setUse(UsageType.SIGNING);

        try {
            signKeyDescriptor.setKeyInfo(getKeyInfoGenerator().generate(signingCredential));
        } catch (SecurityException e) {
            logger.error(e.getMessage(), e);
        }

        return signKeyDescriptor;
    }

    public KeyDescriptor generateEncryptionKeyDescriptor(Credential signingCredential) {
        KeyDescriptor encryptionKeyDescriptor = new KeyDescriptorBuilder().buildObject();

        encryptionKeyDescriptor.setUse(UsageType.ENCRYPTION);

        try {
            encryptionKeyDescriptor.setKeyInfo(getKeyInfoGenerator().generate(signingCredential));
        } catch (SecurityException e) {
            logger.error(e.getMessage(), e);
        }

        return encryptionKeyDescriptor;
    }

}