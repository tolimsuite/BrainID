package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Open API 用户")
@RestController
@RequestMapping("/api/idm/Users")
public class OpenApiUserController {

    private static final int MAX_PAGE_SIZE = 200;

    private final UserInfoService userInfoService;

    public OpenApiUserController(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

    @Operation(summary = "读取用户", operationId = "openApiUserGet")
    @GetMapping("/{id}")
    public UserView get(@PathVariable String id, HttpServletRequest request) {
        String instId = OpenApiPrincipal.require(request).instId();
        UserInfo user = userInfoService.get(id);
        if (user == null || !instId.equals(user.getInstId())) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + id);
        }
        return view(user);
    }

    @Operation(summary = "查询用户", operationId = "openApiUserSearch")
    @GetMapping
    public UserPage search(@RequestParam(defaultValue = "1") int pageNumber,
                           @RequestParam(defaultValue = "20") int pageSize,
                           @RequestParam(required = false) String username,
                           @RequestParam(required = false) String displayName,
                           HttpServletRequest request) {
        String instId = OpenApiPrincipal.require(request).instId();
        int size = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        UserInfo query = new UserInfo();
        query.setInstId(instId);
        if (StringUtils.isNotBlank(username)) {
            query.setUsername(username);
        }
        if (StringUtils.isNotBlank(displayName)) {
            query.setDisplayName(displayName);
        }
        query.setPageNumber(pageNumber);
        query.setPageSize(size);
        JpaPageResults<UserInfo> results = userInfoService.fetchPageResults(query);
        List<UserView> rows = results.getRows() == null
                ? List.of()
                : results.getRows().stream().map(OpenApiUserController::view).toList();
        return new UserPage(rows, results.getPage(), results.getTotalPage(), results.getRecords());
    }

    private static UserView view(UserInfo user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.getMobile(),
                user.getStatus(),
                user.getDepartmentId(),
                user.getEmployeeNumber());
    }

    public record UserView(
            String id,
            String username,
            String displayName,
            String email,
            String mobile,
            int status,
            String departmentId,
            String employeeNumber) {
    }

    public record UserPage(
            List<UserView> rows,
            int page,
            int totalPage,
            long records) {
    }
}