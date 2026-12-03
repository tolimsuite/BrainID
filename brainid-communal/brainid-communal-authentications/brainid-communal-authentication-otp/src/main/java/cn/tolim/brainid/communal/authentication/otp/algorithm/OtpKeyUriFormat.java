package cn.tolim.brainid.communal.authentication.otp.algorithm;

public class OtpKeyUriFormat {

    String crypto = "HmacSHA1";
    String type;
    String secret;
    String issuer;
    String domain;
    int digits = 6;
    Long counter = 0L;
    int period = 30;
    String account;

    public OtpKeyUriFormat() {

    }

    public OtpKeyUriFormat(String type, String secret) {
        this.type = type;
        this.secret = secret;
    }

    public OtpKeyUriFormat(String type, String secret, String issuer) {
        this.type = type;
        this.secret = secret;
        this.issuer = issuer;
    }

    public OtpKeyUriFormat(String crypto, String type, String secret, String issuer, String domain, int digits,
                           Long counter, int period, String account) {
        super();
        this.crypto = crypto;
        this.type = type;
        this.secret = secret;
        this.issuer = issuer;
        this.domain = domain;
        this.digits = digits;
        this.counter = counter;
        this.period = period;
        this.account = account;
    }

    public OtpKeyUriFormat(String type, String issuer, String domain, int digits, int period) {
        super();
        this.type = type;
        this.issuer = issuer;
        this.domain = domain;
        this.digits = digits;
        this.period = period;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public int getDigits() {
        return digits;
    }

    public void setDigits(int digits) {
        this.digits = digits;
    }

    public Long getCounter() {
        return counter;
    }

    public void setCounter(Long counter) {
        this.counter = counter;
    }

    public int getPeriod() {
        return period;
    }

    public void setPeriod(int period) {
        this.period = period;
    }

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public String getCrypto() {
        return crypto;
    }

    public void setCrypto(String crypto) {
        this.crypto = crypto;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }

    public String format() {
        return format(this.account);
    }

    public String format(String account) {
        StringBuffer uri = new StringBuffer("otpauth://");
        uri.append(type).append("/");
        if (null != this.domain) {
            uri.append(this.domain).append("/").append(account);
        } else {
            uri.append(account);
        }
        uri.append("?secret=").append(secret);

        if (null != issuer) {
            uri.append("&issuer=").append(issuer);
        }
        if (digits != 6) {
            uri.append("&digits=").append(digits);
        }

        if (type.equalsIgnoreCase(Types.TOTP) && period != 30) {
            uri.append("&period=").append(period);
        }

        if (type.equalsIgnoreCase(Types.HOTP)) {
            uri.append("&counter=").append(counter);
        }

        return uri.toString();
    }

    @Override
    public String toString() {
        return "KeyUriFormat [crypto=" + crypto + ", type=" + type + ", secret=" + secret + ", issuer=" + issuer
                + ", domain=" + domain + ", digits=" + digits + ", counter=" + counter + ", period=" + period
                + ", account=" + account + "]";
    }

    public class Types {
        public static final String HOTP = "hotp";
        public static final String TOTP = "totp";

    }

}
