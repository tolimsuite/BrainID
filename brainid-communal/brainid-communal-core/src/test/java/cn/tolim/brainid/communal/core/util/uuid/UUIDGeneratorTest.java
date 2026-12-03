package cn.tolim.brainid.communal.core.util.uuid;

import cn.tolim.brainid.communal.core.id.UUIDGenerator;
import cn.tolim.brainid.communal.core.id.uuid.UUID;
import org.junit.jupiter.api.Test;

import java.util.Date;

public class UUIDGeneratorTest {

    @Test
    public void test() {
        Date sd = new Date();

        UUIDGenerator generated = new UUIDGenerator();
        generated.toString();

        Date ed = new Date();
        System.out.println("usertime " + (ed.getTime() - sd.getTime()));


        System.out.println("JDK UUID");
        Date ssd = new Date();
        UUID.generate().toString();
        Date sed = new Date();
        System.out.println("usertime " + (sed.getTime() - ssd.getTime()));

        UUIDGenerator.version(new UUIDGenerator(UUID.generate().toString()));


    }

}
