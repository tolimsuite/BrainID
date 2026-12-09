package cn.tolim.brainid.authentication.core.jackjson;

import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import com.fasterxml.jackson.annotation.*;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
@JsonAutoDetect(
    fieldVisibility = JsonAutoDetect.Visibility.ANY,
    isGetterVisibility = JsonAutoDetect.Visibility.NONE,
    getterVisibility = JsonAutoDetect.Visibility.NONE,
    creatorVisibility = JsonAutoDetect.Visibility.ANY)
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class IdentityProviderNotBindAuthenticationTokenMixin {
  @JsonCreator
  IdentityProviderNotBindAuthenticationTokenMixin(
      @JsonProperty("principal") IdentityProviderUserDetails principal) {}
}
