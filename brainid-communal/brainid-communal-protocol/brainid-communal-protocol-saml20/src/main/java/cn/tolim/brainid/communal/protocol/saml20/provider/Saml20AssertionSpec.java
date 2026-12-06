package cn.tolim.brainid.communal.protocol.saml20.provider;

public record Saml20AssertionSpec(String audience, String recipient, int validitySeconds,
                                  Saml20AssertionSpec.User user) {

    public Saml20AssertionSpec {
        audience = requireText(audience, "audience");
        recipient = requireText(recipient, "recipient");
        if (validitySeconds <= 0) {
            throw new IllegalArgumentException(
                    "validitySeconds must be positive: " + validitySeconds);
        }
        if (user == null) {
            throw new IllegalArgumentException("user is required");
        }
    }

    public record User(String nameId, String nameIdFormat, String instId,
                       String displayName, String email, String mobile,
                       String employeeNumber, String department, String title,
                       String givenName, String familyName) {

        public User {
            nameId = requireText(nameId, "nameId");
        }
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }
}