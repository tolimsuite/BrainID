package cn.tolim.brainid.support.trace;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.Ordered;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.JdkIdGenerator;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class TraceFilter extends OncePerRequestFilter implements Ordered {

  public static final String HEADER_NAME_REQUEST_ID = "request-id";

  private final JdkIdGenerator jdkIdGenerator = new JdkIdGenerator();

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {

    String reqId = request.getParameter(HEADER_NAME_REQUEST_ID);
    if (StringUtils.isNoneBlank(reqId)) {
      reqId = request.getHeader(HEADER_NAME_REQUEST_ID);
    }
    if (StringUtils.isBlank(reqId)) {

      reqId = jdkIdGenerator.generateId().toString().replace("-", "");
    }
    TraceUtils.put(reqId);
    response.addHeader(HEADER_NAME_REQUEST_ID, reqId);
    filterChain.doFilter(request, response);
    TraceUtils.remove();
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }
}
