package cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ActiveDirectoryUser {
    public static final List<String> OBJECTCLASS = new ArrayList<>(Arrays.asList("top", "person", "organizationalPerson", "user"));

    public static final String objectClass = "user";

    public static final String CN = "cn";
    public static final String NAME = "name";
    public static final String UID = "uid";

    public static final String GIVENNAME = "givenName";
    public static final String SN = "sn";
    public static final String INITIALS = "initials";
    public static final String DESCRIPTION = "description";
    public static final String PHYSICALDELIVERYOFFICENAME = "physicalDeliveryOfficeName";
    public static final String MAIL = "mail";
    public static final String WWWHOMEPAGE = "wwwHomePage";
    public static final String DISPLAYNAME = "displayName";

    public static final String TELEPHONENUMBER = "telephoneNumber";
    public static final String OTHERTELEPHONE = "otherTelephone";
    public static final String PAGER = "pager";
    public static final String PAGEROTHER = "pagerOther";
    public static final String MOBILE = "mobile";
    public static final String OTHERMOBILE = "otherMobile";
    public static final String FACSIMILETELEPHONENUMBER = "facsimileTelephoneNumber";
    public static final String OTHERFACSIMILETELEPHONENUMBER = "otherFacsimileTelephoneNumber";
    public static final String IPPHONE = "ipPhone";
    public static final String OTHERIPPHONE = "otherIpPhone";
    public static final String INFO = "info";
    public static final String HOMEPHONE = "homePhone";

    public static final String USERPRINCIPALNAME = "userPrincipalName";
    public static final String SAMACCOUNTNAME = "sAMAccountname";
    public static final String LOGONHOURS = "logonHours";
    public static final String LOGONWORKSTATION = "logonWorkstation";
    public static final String USERACCOUNTCONTROL = "userAccountControl";
    public static final String PWDLASTSET = "pwdLastSet";
    public static final String ACCOUNTEXPIRES = "accountExpires";

    public static final String CO = "co";
    public static final String C = "c";
    public static final String COUNTRYCODE = "countryCode";
    public static final String ST = "st";
    public static final String L = "l";
    public static final String STREETADDRESS = "streetAddress";
    public static final String POSTOFFICEBOX = "postOfficeBox";
    public static final String POSTALCODE = "postalCode";

    public static final String TITLE = "title";
    public static final String COMPANY = "company";
    public static final String DEPARTMENT = "department";
    public static final String EMPLOYEENUMBER = "employeeNumber";
    public static final String OU = "ou";
    public static final String DEPARTMENTNUMBER = "departmentNumber";

    public static final String MANAGER = "manager";
    public static final String DIRECTREPORTS = "directReports";

    public static final String MEMBER = "member";
    public static final String MEMBEROF = "memberOf";
    public static final String PRIMARYGROUPID = "primaryGroupID";

    public static final String UNICODEPWD = "unicodePwd";
    public static final String DISTINGUISHEDNAME = "distinguishedname";

    public static final String MANAGERNAME = "managerName";
    public static final String USERNAME = "username";
    public static final String USERTYPE = "userType";
    public static final String GENDER = "gender";
    public static final String USERSTATUS = "status";
    public static final String FIRSTNAME = "firstName";
    public static final String LASTNAME = "lastName";
    public static final String EMAIL = "email";

    public static byte[] encodePassword(String password) throws UnsupportedEncodingException {
        return ("\"" + password + "\"").getBytes("UTF-16LE");
    }

}
