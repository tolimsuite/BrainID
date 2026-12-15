package cn.tolim.brainid.protocol.cas;

import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_GRANTING_TICKET_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_TICKET_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.TICKET_PREFIX;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.util.Assert;

public class InMemoryCasTicketService implements CasTicketService {

  private final Map<String, CasTicket> tickets = new ConcurrentHashMap<>();

  @Override
  public String issue(CasProtocolConfig config, UserDetails user, String serviceUrl) {
    Duration timeToLive = requireTimeToLive(config);
    Instant issuedAt = Instant.now();
    String ticket = TICKET_PREFIX + RandomStringUtils.secure().nextAlphanumeric(48);
    tickets.put(
        ticket,
        CasTicket.builder()
            .ticketType("ST")
            .appId(config.getAppId())
            .userId(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .phone(user.getPhone())
            .fullName(user.getFullName())
            .nickName(user.getNickName())
            .serviceUrl(serviceUrl)
            .issuedAt(issuedAt)
            .expiresAt(issuedAt.plus(timeToLive))
            .proxies(List.of())
            .build());
    return ticket;
  }

  @Override
  public CasTicket validate(CasProtocolConfig config, String serviceUrl, String ticket) {
    CasTicket authorization = tickets.remove(ticket);
    if (authorization == null) {
      return null;
    }
    if (!Objects.equals(config.getAppId(), authorization.getAppId())
        || !Objects.equals(serviceUrl, authorization.getServiceUrl())
        || authorization.getExpiresAt() == null
        || authorization.getExpiresAt().isBefore(Instant.now())) {
      return null;
    }
    return authorization;
  }

  @Override
  public String createProxyGrantingTicket(
      CasProtocolConfig config, CasTicket source, List<String> proxies) {
    Duration timeToLive = config.getPgtTimeToLive();
    Assert.notNull(timeToLive, "CAS PGT time to live must not be null");
    Instant issuedAt = Instant.now();
    String pgtId =
        PROXY_GRANTING_TICKET_PREFIX + RandomStringUtils.secure().nextAlphanumeric(48);
    tickets.put(
        pgtId,
        CasTicket.builder()
            .ticketType("PGT")
            .appId(config.getAppId())
            .userId(source.getUserId())
            .username(source.getUsername())
            .email(source.getEmail())
            .phone(source.getPhone())
            .fullName(source.getFullName())
            .nickName(source.getNickName())
            .serviceUrl(source.getServiceUrl())
            .issuedAt(issuedAt)
            .expiresAt(issuedAt.plus(timeToLive))
            .proxies(List.copyOf(proxies))
            .build());
    return pgtId;
  }

  @Override
  public void deleteProxyGrantingTicket(CasProtocolConfig config, String pgtId) {
    tickets.remove(pgtId);
  }

  @Override
  public CasTicket findProxyGrantingTicket(CasProtocolConfig config, String pgtId) {
    CasTicket pgt = tickets.get(pgtId);
    if (pgt == null
        || !Objects.equals(config.getAppId(), pgt.getAppId())
        || !"PGT".equals(pgt.getTicketType())
        || pgt.getExpiresAt() == null
        || pgt.getExpiresAt().isBefore(Instant.now())) {
      return null;
    }
    return pgt;
  }

  @Override
  public String issueProxyTicket(CasProtocolConfig config, CasTicket pgt, String targetService) {
    Duration timeToLive = requireTimeToLive(config);
    Instant issuedAt = Instant.now();
    String ticket = PROXY_TICKET_PREFIX + RandomStringUtils.secure().nextAlphanumeric(48);
    List<String> proxies = new ArrayList<>(pgt.getProxies());
    proxies.add(pgt.getServiceUrl());
    tickets.put(
        ticket,
        CasTicket.builder()
            .ticketType("PT")
            .appId(config.getAppId())
            .userId(pgt.getUserId())
            .username(pgt.getUsername())
            .email(pgt.getEmail())
            .phone(pgt.getPhone())
            .fullName(pgt.getFullName())
            .nickName(pgt.getNickName())
            .serviceUrl(targetService)
            .issuedAt(issuedAt)
            .expiresAt(issuedAt.plus(timeToLive))
            .proxies(List.copyOf(proxies))
            .build());
    return ticket;
  }

  private Duration requireTimeToLive(CasProtocolConfig config) {
    Duration timeToLive = config.getTicketTimeToLive();
    Assert.notNull(timeToLive, "CAS ticket time to live must not be null");
    return timeToLive;
  }
}
