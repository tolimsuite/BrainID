package cn.tolim.brainid.auth.authentication;

public record AuthenticationPolicyDecision(
    boolean allowed, boolean mfaRequired, String matchedPolicyId) {

  public static AuthenticationPolicyDecision allow() {
    return new AuthenticationPolicyDecision(true, false, null);
  }

  public static AuthenticationPolicyDecision deny(String policyId) {
    return new AuthenticationPolicyDecision(false, false, policyId);
  }

  public static AuthenticationPolicyDecision allowWithMfa(String policyId) {
    return new AuthenticationPolicyDecision(true, true, policyId);
  }
}
