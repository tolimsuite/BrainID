package cn.tolim.brainid.communal.protocol.saml20.metadata;

import org.opensaml.DefaultBootstrap;
import org.opensaml.common.xml.SAMLConstants;
import org.opensaml.saml2.metadata.*;
import org.opensaml.saml2.metadata.impl.*;
import org.opensaml.xml.ConfigurationException;
import org.opensaml.xml.XMLObject;
import org.opensaml.xml.XMLObjectBuilder;
import org.opensaml.xml.XMLObjectBuilderFactory;
import org.opensaml.xml.io.*;
import org.opensaml.xml.parse.BasicParserPool;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.Credential;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.security.keyinfo.KeyInfoGenerator;
import org.opensaml.xml.security.x509.X509KeyInfoGeneratorFactory;
import org.opensaml.xml.util.XMLHelper;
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

    protected static XMLObjectBuilderFactory builderFactory;

    protected static MarshallerFactory marshallerFactory;

    protected static UnmarshallerFactory unmarshallerFactory;

    public MetadataGenerator() {
        try {
            parser = new BasicParserPool();
            parser.setNamespaceAware(true);
            DefaultBootstrap.bootstrap();
            builderFactory = org.opensaml.xml.Configuration.getBuilderFactory();
            marshallerFactory = org.opensaml.xml.Configuration.getMarshallerFactory();
            unmarshallerFactory = org.opensaml.xml.Configuration.getUnmarshallerFactory();
        } catch (ConfigurationException e) {
            logger.error("Unable to initialize SAML metadata generator", e);
            throw new IllegalStateException("Unable to initialize SAML metadata generator", e);
        }

    }

    @SuppressWarnings("rawtypes")
    public static XMLObject buildXMLObject(QName objectQName) {
        XMLObjectBuilder builder = builderFactory.getBuilder(objectQName);
        if (builder == null) {
            throw new IllegalStateException("Unable to locate XML builder for " + objectQName);
        }
        return builder.buildObject(objectQName.getNamespaceURI(), objectQName.getLocalPart(), objectQName.getPrefix());
    }

    public static XMLObject unmarshallElement(Document doc) {
        try {
            Element samlElement = doc.getDocumentElement();

            Unmarshaller unmarshaller = org.opensaml.xml.Configuration.getUnmarshallerFactory().getUnmarshaller(samlElement);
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
        Marshaller marshaller = marshallerFactory.getMarshaller(xmlObject);
        if (marshaller == null) {
            throw new IllegalStateException(
                    "Unable to locate marshaller for " + xmlObject.getElementQName());
        }

        try {
            Element generatedDOM = marshaller.marshall(xmlObject, parser.newDocument());
            if (logger.isDebugEnabled()) {
                logger.debug("Marshalled DOM was " + XMLHelper.nodeToString(generatedDOM));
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

            Marshaller marshaller = marshallerFactory.getMarshaller(entityDescriptor);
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
        LocalizedString orglocalizedString = new LocalizedString();
        orglocalizedString.setLocalizedString(name);
        organizationName.setName(orglocalizedString);
        organization.getOrganizationNames().add(organizationName);

        OrganizationDisplayName organizationDisplayName = new OrganizationDisplayNameBuilder().buildObject();
        LocalizedString localizedString = new LocalizedString();
        localizedString.setLocalizedString(displayName);
        organizationDisplayName.setName(localizedString);
        organization.getDisplayNames().add(organizationDisplayName);

        OrganizationURL organizationURL = new OrganizationURLBuilder().buildObject();
        LocalizedString urllocalizedString = new LocalizedString();
        urllocalizedString.setLocalizedString(url);
        organizationURL.setURL(urllocalizedString);
        organization.getURLs().add(organizationURL);

        return organization;
    }

    public ContactPerson getContactPerson(String companyName, String givenName, String surName, String emailAddress, String telephoneNumber, ContactPersonTypeEnumeration contactPersonType) {
        ContactPerson contactPerson = (ContactPerson) buildXMLObject(ContactPerson.DEFAULT_ELEMENT_NAME);

        contactPerson.setType(contactPersonType);

        Company company = new CompanyBuilder().buildObject();
        company.setName(companyName);
        contactPerson.setCompany(company);

        GivenName contactPersonGivenName = (new GivenNameBuilder()).buildObject();
        contactPersonGivenName.setName(givenName);
        contactPerson.setGivenName(contactPersonGivenName);

        SurName contactPersonSurName = new SurNameBuilder().buildObject();
        contactPersonSurName.setName(surName);
        contactPerson.setSurName(contactPersonSurName);

        EmailAddress contactPersonEmailAddress = (new EmailAddressBuilder()).buildObject();
        contactPersonEmailAddress.setAddress(emailAddress);
        contactPerson.getEmailAddresses().add(contactPersonEmailAddress);

        TelephoneNumber contactPersonTelephoneNumber = (new TelephoneNumberBuilder()).buildObject();
        contactPersonTelephoneNumber.setNumber(telephoneNumber);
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
        nameIDFormat.setFormat(nameIDType);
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
