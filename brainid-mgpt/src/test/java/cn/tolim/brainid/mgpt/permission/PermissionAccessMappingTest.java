package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.access.AccessController;
import cn.tolim.brainid.mgpt.file.FileUploadController;
import cn.tolim.brainid.mgpt.history.HistoryController;
import cn.tolim.brainid.mgpt.session.SessionController;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionAccessMappingTest {

    @Test
    void allBatchFiveEndpointsAreMapped() {
        List<Class<?>> controllers = List.of(
                AccessController.class,
                SessionController.class,
                PermissionController.class,
                PermissionRoleController.class,
                ResourcesController.class,
                RoleMemberController.class,
                RolesController.class,
                HistoryController.class,
                FileUploadController.class);

        List<Method> mappings = controllers.stream()
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(method -> AnnotatedElementUtils.findMergedAnnotation(
                        method, RequestMapping.class) != null)
                .toList();
        Set<String> paths = mappings.stream()
                .flatMap(method -> Arrays.stream(
                        AnnotatedElementUtils.findMergedAnnotation(
                                method, RequestMapping.class).value()))
                .collect(Collectors.toSet());

        assertThat(mappings).hasSize(43);
        assertThat(paths).contains(
                "/appsInGroup", "/appsNotInGroup", "/add", "/delete",
                "/fetch", "/terminate", "/update", "/get", "/query",
                "/get/{id}", "/chain/{id}", "/effective", "/tree",
                "/memberInRole", "/memberNotInRole",
                "/memberPostNotInRole", "/rolesNoMember", "/addMember2Roles",
                "/groupsInRole", "/groupsNotInRole", "/count",
                "/connectorHistory/fetch", "/loginAppsHistory/fetch",
                "/loginHistory/fetch", "/synchronizerHistory/fetch",
                "/systemLogs/fetch", "");
    }
}
