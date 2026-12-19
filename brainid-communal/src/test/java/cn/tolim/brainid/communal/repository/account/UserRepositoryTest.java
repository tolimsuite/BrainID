package cn.tolim.brainid.communal.repository.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

class UserRepositoryTest {

  @Test
  void updatingEmailMarksItVerified() throws NoSuchMethodException {
    assertThat(updateQuery("updateByIdAndEmail", String.class, String.class))
        .contains("emailVerified=true");
  }

  @Test
  void updatingPhoneMarksItVerifiedAndStoresAreaCode() throws NoSuchMethodException {
    assertThat(updateQuery("updateByIdAndPhone", String.class, String.class, String.class))
        .contains("phoneVerified=true")
        .contains("phoneAreaCode=:phoneAreaCode");
  }

  private static String updateQuery(String methodName, Class<?>... parameterTypes)
      throws NoSuchMethodException {
    Method method = UserRepository.class.getMethod(methodName, parameterTypes);
    return String.join(" ", method.getAnnotation(Query.class).value());
  }
}
