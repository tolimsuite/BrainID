package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class IdentitySourceProviderNotSupportedException extends BrainIdException {
  public IdentitySourceProviderNotSupportedException() {
    super(
        "identity_source_provider_not_supported",
        Messages.get("error.communal.identity_source.provider_not_supported"),
        DEFAULT_STATUS);
  }
}
