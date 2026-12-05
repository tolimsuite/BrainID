package cn.tolim.brainid.mgpt.dashboard;

public enum MilestoneKey {

    FIRST_USER("first-user", "First user"),
    TEN_USERS("ten-users", "Ten users"),
    FIRST_LOGIN("first-login", "First login"),
    FIRST_APP("first-app", "First app"),
    FIRST_MFA_USER("first-mfa-user", "First MFA user"),
    FIRST_INVITATION_ACCEPTED("first-invitation-accepted", "First invitation accepted"),
    FIRST_WEBHOOK("first-webhook", "First webhook");

    private final String key;

    private final String label;

    MilestoneKey(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }
}