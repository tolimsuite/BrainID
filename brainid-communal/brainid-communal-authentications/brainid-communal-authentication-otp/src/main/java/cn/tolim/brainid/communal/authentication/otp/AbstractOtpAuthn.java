package cn.tolim.brainid.communal.authentication.otp;

import cn.tolim.brainid.communal.authentication.otp.token.AbstractOtpTokenStore;
import cn.tolim.brainid.communal.authentication.otp.token.InMemoryOtpTokenStore;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public abstract class AbstractOtpAuthn {
    protected AbstractOtpTokenStore optTokenStore = new InMemoryOtpTokenStore();

    protected int interval = 30;

    // OTP length defaults to six digits and must stay between four and ten.
    protected int digits = 6;

    protected String crypto = "HmacSHA1";

    protected String defaultEncoding = "utf-8";
    protected String otpType = OtpTypes.TIMEBASED_OTP;
    StringGenerator stringGenerator;

    public abstract boolean produce(UserInfo userInfo);

    public abstract boolean validate(UserInfo userInfo, String token);

    public abstract boolean validate(String sharedSecret, String token);

    protected String defaultProduce(UserInfo userInfo) {
        return genToken(userInfo);
    }

    public String genToken(UserInfo userInfo) {
        if (stringGenerator == null) {
            stringGenerator = new StringGenerator(StringGenerator.DEFAULT_CODE_NUMBER, digits);
        }
        return stringGenerator.randomGenerate();
    }

    public int getInterval() {
        return interval;
    }

    public void setInterval(int interval) {
        this.interval = interval;
    }

    public int getDigits() {
        return digits;
    }

    public void setDigits(int digits) {
        this.digits = digits;
    }

    public String getCrypto() {
        return crypto;
    }

    public void setCrypto(String crypto) {
        this.crypto = crypto;
    }

    public String getOtpType() {
        return otpType;
    }

    public void setOtpType(String optType) {
        this.otpType = optType;
    }

    public void setOptTokenStore(AbstractOtpTokenStore optTokenStore) {
        this.optTokenStore = optTokenStore;
    }

    public AbstractOtpTokenStore getOptTokenStore() {
        return optTokenStore;
    }

    public void initPropertys() {

    }

    public String getDefaultEncoding() {
        return defaultEncoding;
    }

    public void setDefaultEncoding(String defaultEncoding) {
        this.defaultEncoding = defaultEncoding;
    }

    public static final class OtpTypes {
        public static String MOBILE = "MOBILE";
        public static String SMS = "SMS";
        public static String EMAIL = "EMAIL";
        public static String TIMEBASED_OTP = "TOPT";
        public static String HOTP_OTP = "HOTP";

        public static String RSA_OTP = "RSA";

        public static String CAP_OTP = "CAP";

    }

}
