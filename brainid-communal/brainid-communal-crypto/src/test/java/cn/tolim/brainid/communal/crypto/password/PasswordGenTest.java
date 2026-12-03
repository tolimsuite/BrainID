package cn.tolim.brainid.communal.crypto.password;

public class PasswordGenTest {

    public PasswordGenTest() {
    }

    public static void main(String[] args) {
        PasswordGen gen = new PasswordGen();
        System.out.println(gen.gen(2, 2, 2, 1));
        for (int i = 1; i < 100; i++) {
        }

    }

}
