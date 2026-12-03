package cn.tolim.brainid.communal.synchronizer.core.ldap.constant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class InetOrgPerson {
    public static final List<String> OBJECTCLASS = new ArrayList<>(Arrays.asList("top", "person", "organizationalPerson", "inetOrgPerson"));

    public static final String objectClass = "inetOrgPerson";
    public static final String DISTINGUISHEDNAME = "distinguishedname";
    public static final String SN = "sn";
    public static final String CN = "cn";
    public static final String USERPASSWORD = "userPassword";
    public static final String TELEPHONENUMBER = "telephoneNumber";
    public static final String SEEALSO = "seeAlso";
    public static final String DESCRIPTION = "description";

    public static final String TITLE = "title";
    public static final String X121ADDRESS = "x121Address";
    public static final String REGISTEREDADDRESS = "registeredAddress";
    public static final String DESTINATIONINDICATOR = "destinationIndicator";
    public static final String PREFERREDDELIVERYMETHOD = "preferredDeliveryMethod";
    public static final String TELEXNUMBER = "telexNumber";
    public static final String TELETEXTERMINALIDENTIFIER = "teletexTerminalIdentifier";
    public static final String INTERNATIONALISDNNUMBER = "internationaliSDNNumber";
    public static final String FACSIMILETELEPHONENUMBER = "facsimileTelephoneNumber";
    public static final String STREET = "street";
    public static final String POSTOFFICEBOX = "postOfficeBox";
    public static final String POSTALCODE = "postalCode";
    public static final String POSTALADDRESS = "postalAddress";
    public static final String PHYSICALDELIVERYOFFICENAME = "physicalDeliveryOfficeName";
    public static final String OU = "ou";
    public static final String ST = "st";
    public static final String L = "l";

    public static final String CARLICENSE = "carLicense";
    public static final String DEPARTMENTNUMBER = "departmentNumber";
    public static final String DISPLAYNAME = "displayName";
    public static final String EMPLOYEENUMBER = "employeeNumber";
    public static final String EMPLOYEETYPE = "employeeType";
    public static final String JPEGPHOTO = "jpegPhoto";
    public static final String PREFERREDLANGUAGE = "preferredLanguage";
    public static final String USERSMIMECERTIFICATE = "userSMIMECertificate";
    public static final String USERPKCS12 = "userPKCS12";
    public static final String AUDIO = "audio";
    public static final String BUSINESSCATEGORY = "businessCategory";
    public static final String GIVENNAME = "givenName";
    public static final String HOMEPHONE = "homePhone";
    public static final String HOMEPOSTALADDRESS = "homePostalAddress";
    public static final String INITIALS = "initials";
    public static final String PHOTO = "photo";
    public static final String ROOMNUMBER = "roomNumber";
    public static final String SECRETARY = "secretary";
    public static final String UID = "uid";
    public static final String USERCERTIFICATE = "userCertificate";
    public static final String X500UNIQUEIDENTIFIER = "x500uniqueIdentifier";

    public static final String MAIL = "mail";

    public static final String MOBILE = "mobile";

    public static final String MANAGER = "manager";

    public static final String DEPARTMENT = "department";
    public static final String FIRSTNAME = "firstName";
    public static final String LASTNAME = "lastName";
    public static final String EMAIL = "email";

}
