package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;

import java.io.File;
import java.io.InputStream;

public class Md5Sum {

    public Md5Sum() {
    }

    public static String produce(File file) {
        throw unsupported();
    }

    public static String produce(InputStream is, String fileName) {
        throw unsupported();
    }

    public static boolean check(File file, String md5String) {
        throw unsupported();
    }

    public static boolean check(InputStream is, String md5String) {
        throw unsupported();
    }

    public static boolean checkVersion() {
        throw unsupported();
    }

    private static CryptoUnavailableException unsupported() {
        return new CryptoUnavailableException(
                "MD5 is prohibited; use a spissatus4j SHA-256 or SM3 digest");
    }
}
