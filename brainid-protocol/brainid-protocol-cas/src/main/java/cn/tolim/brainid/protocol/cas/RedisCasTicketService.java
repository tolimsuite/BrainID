package cn.tolim.brainid.protocol.cas;

import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.CAS_PROTOCOL_CACHE_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_GRANTING_TICKET_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.PROXY_TICKET_PREFIX;
import static cn.tolim.brainid.protocol.cas.constant.CasProtocolConstants.TICKET_PREFIX;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.util.Assert;
import tools.jackson.databind.json.JsonMapper;

public class RedisCasTicketService implements CasTicketService {

  private static final String TICKET_KEY_PREFIX = CAS_PROTOCOL_CACHE_PREFIX + "ticket:";
  private static final String PGT_KEY_PREFIX = CAS_PROTOCOL_CACHE_PREFIX + "pgt:";

  private final RedisOperations<String, String> redisOperations;

  private final JsonMapper mapper = JsonMapper.builder().build();

  public RedisCasTicketService(RedisOperations<String, String> redisOperations) {
    Assert.notNull(redisOperations, "redisOperations must not be null");
    this.redisOperations = redisOperations;
  }

  @Override
  public String issue(CasProtocolConfig config, UserDetails user, String serviceUrl) {
    Duration timeToLive = requireTimeToLive(config);
    Instant issuedAt = Instant.now();
    String ticket = TICKET_PREFIX + RandomStringUtils.secure().nextAlphanumeric(48);
    CasTicket authorization =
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
            .build();
    redisOperations
        .opsForValue()
        .set(ticketKey(ticket), mapper.writeValueAsString(authorization), timeToLive);
    return ticket;
  }

  @Override
  public CasTicket validate(CasProtocolConfig config, String serviceUrl, String ticket) {
    String value = redisOperations.opsForValue().getAndDelete(ticketKey(ticket));
    if (value == null) {
      return null;
    }
    CasTicket authorization = mapper.readValue(value, CasTicket.class);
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
    CasTicket pgt =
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
            .build();
    redisOperations
        .opsForValue()
        .set(pgtKey(pgtId), mapper.writeValueAsString(pgt), timeToLive);
    return pgtId;
  }

  @Override
  public void deleteProxyGrantingTicket(CasProtocolConfig config, String pgtId) {
    redisOperations.delete(pgtKey(pgtId));
  }

  @Override
  public CasTicket findProxyGrantingTicket(CasProtocolConfig config, String pgtId) {
    String value = redisOperations.opsForValue().get(pgtKey(pgtId));
    if (value == null) {
      return null;
    }
    CasTicket pgt = mapper.readValue(value, CasTicket.class);
    if (!Objects.equals(config.getAppId(), pgt.getAppId())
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
    CasTicket authorization =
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
            .build();
    redisOperations
        .opsForValue()
        .set(ticketKey(ticket), mapper.writeValueAsString(authorization), timeToLive);
    return ticket;
  }

  private Duration requireTimeToLive(CasProtocolConfig config) {
    Duration timeToLive = config.getTicketTimeToLive();
    Assert.notNull(timeToLive, "CAS ticket time to live must not be null");
    return timeToLive;
  }

  private String ticketKey(String ticket) {
    return TICKET_KEY_PREFIX + CryptoFacade.sha256Hex(ticket);
  }

  private String pgtKey(String pgtId) {
    return PGT_KEY_PREFIX + CryptoFacade.sha256Hex(pgtId);
  }

}
