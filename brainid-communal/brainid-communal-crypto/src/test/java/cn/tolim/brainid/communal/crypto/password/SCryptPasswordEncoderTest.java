package cn.tolim.brainid.communal.crypto.password;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class SCryptPasswordEncoderTest {

    public SCryptPasswordEncoderTest() {
    }

    public static void main(String[] args) {
        BCryptPasswordEncoder pe = new BCryptPasswordEncoder();
        System.out.println(pe.encode("admin"));
    }

}
