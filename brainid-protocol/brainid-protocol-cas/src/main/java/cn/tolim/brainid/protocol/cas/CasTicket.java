package cn.tolim.brainid.protocol.cas;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CasTicket implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private String ticketType;
  private String appId;
  private String userId;
  private String username;
  private String email;
  private String phone;
  private String fullName;
  private String nickName;
  private String serviceUrl;
  private Instant issuedAt;
  private Instant expiresAt;
  private List<String> proxies;

  public List<String> getProxies() {
    return proxies == null ? List.of() : proxies;
  }
}
