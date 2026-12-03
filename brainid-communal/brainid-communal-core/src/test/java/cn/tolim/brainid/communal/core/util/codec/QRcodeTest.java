package cn.tolim.brainid.communal.core.util.codec;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

import java.io.File;


public class QRcodeTest {

    public static void main(String[] args) {
        try {

            String str = """
                        BEGIN:VCARD
                           VERSION:3.0
                           N:石鸣
                           EMAIL:shimh@qq.com
                           TEL:15618726256
                           TEL;CELL:12345678912
                           ADR:上海
                           ORG:
                           Connsec
                           TITLE:技术总监
                           URL:http://blog.csdn.net/lidew521
                           NOTE:呼呼测试下吧。。。
                        END:VCARD
                    """;

            String str1 = """
                        BEGIN:VCARD
                            VERSION:3.0
                            N:Gump;Forrest;;Mr.
                            ORG:Bubba Gump Shrimp Co.
                            TITLE:Shrimp Man
                            TEL;TYPE=WORK,VOICE:(111) 555-12121
                            ADR;TYPE=WORK:;;100 Waters Edge;Baytown;LA;30314;United States of America
                            EMAIL;TYPE=PREF,INTERNET:forrestgump@example.com
                            URL:http://www.johndoe.com
                            GENDER:F
                            REV:2008-04-24T19:52:43Z
                       END:VCARD
                    """;

            System.out.println(str);
            String path = "D:\\hwy.png";
            BitMatrix byteMatrix;
            byteMatrix = new MultiFormatWriter().encode(new String(str1.getBytes("UTF-8"), "iso-8859-1"), BarcodeFormat.QR_CODE, 300, 300);
            File file = new File(path);

            QRCode.writeToPath(byteMatrix, "png", file);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


}
