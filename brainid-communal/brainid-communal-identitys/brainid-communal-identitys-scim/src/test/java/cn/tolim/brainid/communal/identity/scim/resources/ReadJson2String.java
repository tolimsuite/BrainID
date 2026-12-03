package cn.tolim.brainid.communal.identity.scim.resources;

import org.apache.commons.io.FileUtils;

import java.io.File;
import java.util.List;

public class ReadJson2String {

    public static String read(String jsonFileName) {
        try {
            List<String> list = FileUtils.readLines(new File(ReadJson2String.class.getResource(jsonFileName).getFile()), "UTF-8");
            StringBuilder sb = new StringBuilder();
            for (String ss : list) {
                sb.append(ss);
            }
            System.out.println(sb.toString());
            return sb.toString();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
}
