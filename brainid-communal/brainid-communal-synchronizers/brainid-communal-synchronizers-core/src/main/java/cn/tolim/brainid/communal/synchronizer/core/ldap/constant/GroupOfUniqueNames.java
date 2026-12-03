package cn.tolim.brainid.communal.synchronizer.core.ldap.constant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GroupOfUniqueNames {
    public static final String objectClass = "groupOfUniqueNames";
    public static final String DISTINGUISHEDNAME = "distinguishedname";
    public static final String CN = "cn";
    public static final String UNIQUEMEMBER = "uniqueMember";
    public static final String BUSINESSCATEGORY = "businessCategory";
    public static final String SEEALSO = "seeAlso";
    public static final String OWNER = "owner";
    public static final String OU = "ou";
    public static final String O = "o";
    public static final String DESCRIPTION = "description";
    public static List<String> OBJECTCLASS = new ArrayList<>(Arrays.asList("top", "groupOfUniqueNames"));
}
