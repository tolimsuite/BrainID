package cn.tolim.brainid.communal.core.pretty;

import org.junit.jupiter.api.Test;


public class XMLHelperTest {

    @Test
    public void testSqlFormat() {
        String sqlString = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><xml><data><name>brainid</name><age v=\"20\"/></data></xml>";
        System.out.println(XMLHelper.prettyPrintXML(sqlString));
        System.out.println(XMLHelper.transformer(sqlString));
    }

}
