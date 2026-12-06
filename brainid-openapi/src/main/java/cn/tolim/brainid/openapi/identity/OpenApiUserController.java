package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "Open API 用户")
@RestController
@RequestMapping("/open/idm/Users")
public class OpenApiUserController {

    private final OpenApiUserService userService;

    public OpenApiUserController(OpenApiUserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "查询用户", operationId = "openApiUserList")
    @GetMapping
    public OpenApiPage<UserView> list(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(required = false) String userName,
                                      @RequestParam(required = false) String email,
                                      @RequestParam(required = false) String mobile,
                                      HttpServletRequest request) {
        return userService.list(OpenApiTenant.require(request), userName, email, mobile,
                page, size);
    }

    @Operation(summary = "读取用户", operationId = "openApiUserGet")
    @GetMapping("/{id}")
    public UserView get(@PathVariable String id, HttpServletRequest request) {
        return userService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建用户", operationId = "openApiUserCreate")
    @PostMapping
    public ResponseEntity<UserView> create(@Valid @RequestBody UserCreateRequest body,
                                           HttpServletRequest request) {
        UserView created = userService.create(OpenApiTenant.require(request), body);
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @Operation(summary = "更新用户", operationId = "openApiUserUpdate")
    @PutMapping("/{id}")
    public UserView update(@PathVariable String id,
                           @Valid @RequestBody UserUpdateRequest body,
                           HttpServletRequest request) {
        return userService.update(OpenApiTenant.require(request), id, body);
    }

    @Operation(summary = "删除用户", operationId = "openApiUserDelete")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, HttpServletRequest request) {
        userService.delete(OpenApiTenant.require(request), id);
        return ResponseEntity.noContent().build();
    }

    private static URI location(String id) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
    }
}