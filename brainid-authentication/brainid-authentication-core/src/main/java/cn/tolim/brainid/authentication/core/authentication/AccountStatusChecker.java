package cn.tolim.brainid.authentication.core.authentication;

import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.core.userdetails.UserDetails;

public final class AccountStatusChecker {

  private static final AccountStatusUserDetailsChecker CHECKER =
      new AccountStatusUserDetailsChecker();

  private AccountStatusChecker() {}

  public static void check(UserDetails userDetails) {
    CHECKER.check(userDetails);
  }
}
