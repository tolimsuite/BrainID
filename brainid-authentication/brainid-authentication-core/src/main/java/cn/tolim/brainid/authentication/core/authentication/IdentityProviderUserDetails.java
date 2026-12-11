package cn.tolim.brainid.authentication.core.authentication;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Map;
import lombok.Getter;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

@Getter
public class IdentityProviderUserDetails {

  private final String email;

  private final String mobile;

  private final String nickName;

  private final String avatarUrl;

  private final String openId;

  private final String stateCode;

  public String unionId;

  private final String providerId;

  private final String providerCode;

  private final IdentityProviderType providerType;

  private final Map<String, Object> additionalInfo;

  public static IdpUserDetailsBuilder builder() {
    return new IdpUserDetailsBuilder();
  }

  IdentityProviderUserDetails(
      final String email,
      final String mobile,
      final String nickName,
      final String avatarUrl,
      final String openId,
      final String stateCode,
      final String unionId,
      final String providerId,
      final String providerCode,
      final IdentityProviderType providerType,
      final Map<String, Object> additionalInfo) {
    if (providerId == null) {
      throw new NullPointerException(
          Messages.get("error.authentication.idp_user_details.provider_id_required"));
    } else if (providerType == null) {
      throw new NullPointerException(
          Messages.get("error.authentication.idp_user_details.provider_type_required"));
    } else {
      this.email = email;
      this.mobile = mobile;
      this.nickName = nickName;
      this.avatarUrl = avatarUrl;
      this.openId = openId;
      this.stateCode = stateCode;
      this.unionId = unionId;
      this.providerId = providerId;
      this.providerType = providerType;
      this.providerCode = providerCode;
      this.additionalInfo = additionalInfo;
    }
  }

  @JsonPOJOBuilder(withPrefix = "")
  public static class IdpUserDetailsBuilder {

    private String email;

    private String mobile;

    private String nickName;

    private String avatarUrl;

    private String openId;

    private String stateCode;

    private String unionId;

    private String providerId;

    private String providerCode;

    private IdentityProviderType providerType;

    private Map<String, Object> additionalInfo;

    IdpUserDetailsBuilder() {}

    public IdpUserDetailsBuilder email(final String email) {
      this.email = email;
      return this;
    }

    public IdpUserDetailsBuilder mobile(final String mobile) {
      this.mobile = mobile;
      return this;
    }

    public IdpUserDetailsBuilder nickName(final String nickName) {
      this.nickName = nickName;
      return this;
    }

    public IdpUserDetailsBuilder avatarUrl(final String avatarUrl) {
      this.avatarUrl = avatarUrl;
      return this;
    }

    public IdpUserDetailsBuilder openId(final String openId) {
      this.openId = openId;
      return this;
    }

    public IdpUserDetailsBuilder stateCode(final String stateCode) {
      this.stateCode = stateCode;
      return this;
    }

    public IdpUserDetailsBuilder unionId(final String unionId) {
      this.unionId = unionId;
      return this;
    }

    public IdpUserDetailsBuilder providerId(final String providerId) {
      if (providerId == null) {
        throw new NullPointerException(
            Messages.get("error.authentication.idp_user_details.provider_id_required"));
      } else {
        this.providerId = providerId;
        return this;
      }
    }

    public IdpUserDetailsBuilder providerCode(final String providerCode) {
      if (providerCode == null) {
        throw new NullPointerException(
            Messages.get("error.authentication.idp_user_details.provider_code_required"));
      } else {
        this.providerCode = providerCode;
        return this;
      }
    }

    public IdpUserDetailsBuilder providerType(final IdentityProviderType providerType) {
      if (providerType == null) {
        throw new NullPointerException(
            Messages.get("error.authentication.idp_user_details.provider_type_required"));
      } else {
        this.providerType = providerType;
        return this;
      }
    }

    public IdpUserDetailsBuilder additionalInfo(final Map<String, Object> additionalInfo) {
      this.additionalInfo = additionalInfo;
      return this;
    }

    public IdentityProviderUserDetails build() {
      return new IdentityProviderUserDetails(
          this.email,
          this.mobile,
          this.nickName,
          this.avatarUrl,
          this.openId,
          this.stateCode,
          this.unionId,
          this.providerId,
          this.providerCode,
          this.providerType,
          this.additionalInfo);
    }
  }
}
