package cn.tolim.brainid.protocol.cas.constant;

import static cn.tolim.brainid.protocol.core.constant.ProtocolConstants.PROTOCOL_CACHE_PREFIX;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

public class CasProtocolConstants {

  public static final String CAS_PROTOCOL_CACHE_PREFIX = PROTOCOL_CACHE_PREFIX + "cas" + COLON;

  public static final String SERVICE = "service";
  public static final String TICKET = "ticket";
  public static final String PGT_URL = "pgtUrl";
  public static final String TARGET_SERVICE = "targetService";
  public static final String PROXY_GRANTING_TICKET = "pgt";
  public static final String TICKET_PREFIX = "ST-";
  public static final String PROXY_TICKET_PREFIX = "PT-";
  public static final String PROXY_GRANTING_TICKET_PREFIX = "PGT-";
  public static final String PROXY_GRANTING_TICKET_IOU_PREFIX = "PGTIOU-";
}
