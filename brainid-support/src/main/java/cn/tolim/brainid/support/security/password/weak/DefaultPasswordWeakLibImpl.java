package cn.tolim.brainid.support.security.password.weak;

import cn.tolim.brainid.support.i18n.Messages;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class DefaultPasswordWeakLibImpl implements PasswordWeakLib {

  private static final String DICTIONARY_PATH = "/dictionaries/10k-most-common.txt";

  private final Set<String> words = new HashSet<>();

  public DefaultPasswordWeakLibImpl() {
    try (InputStream input = getClass().getResourceAsStream(DICTIONARY_PATH)) {
      Objects.requireNonNull(input, "Weak password dictionary not found");
      try (BufferedReader reader =
          new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
        reader.lines().filter(line -> !line.isBlank()).forEach(words::add);
      }
    } catch (IOException e) {
      throw new IllegalStateException(
          Messages.get("error.support.password.weak_dictionary_load_failed"), e);
    }
  }

  @Override
  public List<String> getWordList() {
    return List.copyOf(words);
  }

  @Override
  public Boolean wordExists(String word) {
    return words.contains(word);
  }
}
