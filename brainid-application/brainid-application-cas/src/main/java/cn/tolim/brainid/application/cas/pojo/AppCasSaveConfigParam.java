package cn.tolim.brainid.application.cas.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Set;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
@Schema(description = "CAS application configuration parameters")
public class AppCasSaveConfigParam implements Serializable {

  @Serial private static final long serialVersionUID = 7257798528680745281L;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotEmpty(message = "{validation.application.cas.service_urls.required}")
  @Schema(description = "Allowed CAS service URLs")
  private Set<@NotBlank(message = "{validation.application.cas.service_url.required}") @URL(message = "{validation.application.cas.service_url.invalid}") String> serviceUrls;

  @NotNull(message = "{validation.application.cas.ticket_ttl.required}")
  @Min(value = 10, message = "{validation.application.cas.ticket_ttl.range}")
  @Max(value = 600, message = "{validation.application.cas.ticket_ttl.range}")
  @Schema(description = "Service ticket TTL in seconds")
  private Integer ticketTimeToLive;

  @NotNull(message = "{validation.application.cas.pgt_ttl.required}")
  @Min(value = 60, message = "{validation.application.cas.pgt_ttl.range}")
  @Max(value = 2592000, message = "{validation.application.cas.pgt_ttl.range}")
  @Schema(description = "Proxy granting ticket TTL in seconds")
  private Integer pgtTimeToLive;
}
