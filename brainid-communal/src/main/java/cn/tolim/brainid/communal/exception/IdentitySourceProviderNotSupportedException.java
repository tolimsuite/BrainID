package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class IdentitySourceProviderNotSupportedException extends BrainIdException {
  public IdentitySourceProviderNotSupportedException() {
    super(
        "identity_source_provider_not_supported",
        "Identity source provider not supported",
        DEFAULT_STATUS);
  }
}
