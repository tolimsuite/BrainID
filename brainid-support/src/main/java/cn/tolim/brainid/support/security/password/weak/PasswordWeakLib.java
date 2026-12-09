package cn.tolim.brainid.support.security.password.weak;

public interface PasswordWeakLib {

  java.util.List<String> getWordList();

  Boolean wordExists(String word);
}
