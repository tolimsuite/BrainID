package cn.tolim.brainid.core.security.session;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
public class Session implements Serializable {

  @Serial private static final long serialVersionUID = 8850489178248613501L;

  private String sessionId;

  private final String id;

  private final String username;

  private GeoLocation geoLocation;

  private UserAgent userAgent;

  private UserType userType;

  private String authenticationProvider;

  @JsonFormat(pattern = BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime authenticationTime;

  @JsonFormat(pattern = BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime lastRequestTime;
}
