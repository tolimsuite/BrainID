package cn.tolim.brainid.openapi.identity;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiRequestValidationTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsUserCreationWithoutUsername() {
        UserCreateRequest request = new UserCreateRequest(
                " ", null, null, "alice@example.com", null, null, null);

        Set<ConstraintViolation<UserCreateRequest>> violations = validator.validate(request);

        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("username");
    }

    @Test
    void rejectsMalformedEmailAndShortPassword() {
        UserCreateRequest request = new UserCreateRequest(
                "alice", "short", null, "not-an-email", null, null, null);

        Set<ConstraintViolation<UserCreateRequest>> violations = validator.validate(request);

        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("password", "email");
    }

    @Test
    void acceptsAValidUserCreationRequest() {
        UserCreateRequest request = new UserCreateRequest(
                "alice", "secret-password", "Alice", "alice@example.com", "13800000000",
                "org-1", true);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void rejectsOrganizationCreationWithoutName() {
        OrganizationCreateRequest request = new OrganizationCreateRequest(null, null, null);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("name");
    }

    @Test
    void rejectsEmptyGroupMemberIds() {
        GroupMemberAddRequest request = new GroupMemberAddRequest(List.of(), null);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("memberIds");
    }

    @Test
    void rejectsBlankGroupMemberIds() {
        GroupMemberAddRequest request = new GroupMemberAddRequest(List.of("user-1", " "),
                null);

        Set<ConstraintViolation<GroupMemberAddRequest>> violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getPropertyPath().toString())
                .startsWith("memberIds");
    }

    @Test
    void capsTheNumberOfGroupMemberIds() {
        List<String> memberIds = new java.util.ArrayList<>();
        for (int index = 0; index <= 100; index++) {
            memberIds.add("user-" + index);
        }
        GroupMemberAddRequest request = new GroupMemberAddRequest(memberIds, null);

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("memberIds");
    }
}