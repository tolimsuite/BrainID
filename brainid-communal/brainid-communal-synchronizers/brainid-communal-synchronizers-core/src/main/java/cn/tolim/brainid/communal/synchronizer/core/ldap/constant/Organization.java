package cn.tolim.brainid.communal.synchronizer.core.ldap.constant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Organization {
    public static final String objectClass = "organization";
    public static final String DISTINGUISHEDNAME = "distinguishedname";
    public static final String O = "o";
    public static final String USERPASSWORD = "userPassword";
    public static final String SEARCHGUIDE = "searchGuide";
    public static final String SEEALSO = "seeAlso";
    public static final String DESCRIPTION = "description";
    public static final String BUSINESSCATEGORY = "businessCategory";
    public static final String X121ADDRESS = "x121Address";
    public static final String REGISTEREDADDRESS = "registeredAddress";
    public static final String DESTINATIONINDICATOR = "destinationIndicator";
    public static final String PREFERREDDELIVERYMETHOD = "preferredDeliveryMethod";
    public static final String TELEXNUMBER = "telexNumber";
    public static final String TELETEXTERMINALIDENTIFIER = "teletexTerminalIdentifier";
    public static final String TELEPHONENUMBER = "telephoneNumber";
    public static final String INTERNATIONALISDNNUMBER = "internationaliSDNNumber";
    public static final String FACSIMILETELEPHONENUMBER = "facsimileTelephoneNumber";
    public static final String STREET = "street";
    public static final String POSTOFFICEBOX = "postOfficeBox";
    public static final String POSTALCODE = "postalCode";
    public static final String POSTALADDRESS = "postalAddress";
    public static final String PHYSICALDELIVERYOFFICENAME = "physicalDeliveryOfficeName";
    public static final String ST = "st";
    public static final String L = "l";
    public static final String CN = "cn";
    public static List<String> OBJECTCLASS = new ArrayList<>(Arrays.asList("top", "organization"));

}
