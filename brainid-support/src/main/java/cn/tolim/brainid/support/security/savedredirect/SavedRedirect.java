package cn.tolim.brainid.support.security.savedredirect;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.http.HttpMethod;

@Data
public class SavedRedirect implements Serializable {

  @Serial private static final long serialVersionUID = 6530884551410354148L;

  private String action;

  private String rawQuery;

  private String method = HttpMethod.GET.toString();

  private List<Parameter> parameters = new ArrayList<>();

  @Data
  @JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
  public static class Parameter implements Serializable {

    @Serial private static final long serialVersionUID = -2873886962316261616L;

    private String key;

    private String value;
  }
}
