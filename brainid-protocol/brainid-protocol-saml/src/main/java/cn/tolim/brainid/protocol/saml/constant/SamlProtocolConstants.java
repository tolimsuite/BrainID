package cn.tolim.brainid.protocol.saml.constant;

import static cn.tolim.brainid.protocol.core.constant.ProtocolConstants.PROTOCOL_CACHE_PREFIX;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

public class SamlProtocolConstants {

  public static final String SAML_PROTOCOL_CACHE_PREFIX = PROTOCOL_CACHE_PREFIX + "saml" + COLON;

  public static final String NO_AUTHN_CONTEXT =
      "urn:oasis:names:tc:SAML:2.0:ac:classes:unspecified";

  public static final String BEARER_CONFIRMATION = "urn:oasis:names:tc:SAML:2.0:cm:bearer";
}
