package cn.tolim.brainid.protocol.cas;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.List;
import org.jspecify.annotations.Nullable;

public interface CasTicketService {

  String issue(CasProtocolConfig config, UserDetails user, String serviceUrl);

  @Nullable CasTicket validate(CasProtocolConfig config, String serviceUrl, String ticket);

  String createProxyGrantingTicket(
      CasProtocolConfig config, CasTicket source, List<String> proxies);

  void deleteProxyGrantingTicket(CasProtocolConfig config, String pgtId);

  @Nullable CasTicket findProxyGrantingTicket(CasProtocolConfig config, String pgtId);

  String issueProxyTicket(CasProtocolConfig config, CasTicket pgt, String targetService);
}
