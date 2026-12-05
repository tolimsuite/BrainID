package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.group.GroupsController;
import cn.tolim.brainid.mgpt.group.GroupMembersController;
import cn.tolim.brainid.mgpt.organization.OrganizationsController;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class AdminIdentityMappingTest {

    @Test
    void allIdentityBatchTwoEndpointsAreMapped() {
        List<Class<?>> controllers = List.of(
                AccountsController.class,
                UsersController.class,
                OrganizationsController.class,
                GroupsController.class,
                GroupMembersController.class);

        List<Method> mappings = controllers.stream()
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(method -> AnnotatedElementUtils.findMergedAnnotation(
                        method, RequestMapping.class) != null)
                .toList();

        Set<String> paths = mappings.stream()
                .map(method -> AnnotatedElementUtils.findMergedAnnotation(
                        method, RequestMapping.class).value()[0])
                .collect(Collectors.toSet());

        assertThat(mappings).hasSize(41);
        assertThat(paths).contains(
                "/fetch", "/query", "/get/{id}", "/add", "/update", "/delete",
                "/updateStatus", "/getByUsername/{username}", "/randomPassword",
                "/changePassword", "/updateAuthnType", "/import", "/tree",
                "/memberIn", "/memberNotIn", "/noMember", "/addMember2Groups");
    }
}
