package cn.tolim.brainid.communal.core.constant.database;

public class ConstsProperties {

    public static String classPathResource(String propertySource) {
        return propertySource.replaceAll("classpath:", "");
    }

    public static String classPathResource(String propertySource, String active) {
        if (active == null || "".equals(active)) {
            return propertySource.replaceAll("classpath:", "");
        }
        return propertySource.replace(".", "-" + active + ".").replaceAll("classpath:", "");
    }


}
