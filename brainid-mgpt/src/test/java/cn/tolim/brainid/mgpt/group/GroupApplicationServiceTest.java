package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupChange;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupState;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.tree.GroupTreeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GroupApplicationServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private GroupsService groupsService;
    private GroupTreeRepository groupTreeRepository;
    private GroupCommandService groupCommandService;
    private GroupApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        groupsService = mock(GroupsService.class);
        groupTreeRepository = mock(GroupTreeRepository.class);
        groupCommandService = mock(GroupCommandService.class);
        ActorResolver actorResolver = mock(ActorResolver.class);
        when(actorResolver.resolve()).thenReturn(ACTOR);
        service = new GroupApplicationService(
                groupsService,
                groupTreeRepository,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()),
                groupCommandService,
                actorResolver);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void existsUsesQueryResultInsteadOfNonNullContainer() {
        when(groupsService.query(any(Groups.class))).thenReturn(List.of());
        assertThat(service.exists(new GroupQuery(null, "missing", null, null,
                null, null, null, null, null, null, null), currentUser)).isFalse();

        when(groupsService.query(any(Groups.class))).thenReturn(List.of(new Groups()));
        assertThat(service.exists(new GroupQuery(null, "present", null, null,
                null, null, null, null, null, null, null), currentUser)).isTrue();
    }

    @Test
    void protectedGroupCannotBeDeletedByCode() {
        Groups group = group("group-1", "/group-1/");
        group.setGroupCode("ROLE_ADMINISTRATORS");
        when(groupsService.get("group-1", "inst-1")).thenReturn(group);

        service.delete(List.of("group-1"), currentUser);

        verify(groupCommandService, never()).delete(anyString(), anyString(), any());
    }

    @Test
    void groupWithChildrenCannotBeDeleted() {
        Groups group = group("group-1", "/group-1/");
        when(groupsService.get("group-1", "inst-1")).thenReturn(group);
        when(groupTreeRepository.hasChildren("inst-1", "group-1")).thenReturn(true);

        assertThatThrownBy(() -> service.delete(List.of("group-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("child groups");
        verify(groupCommandService, never()).delete(anyString(), anyString(), any());
    }

    @Test
    void deleteAppendsADeletionForEveryDeletableGroup() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "/group-1/"));

        service.delete(List.of("group-1"), currentUser);

        verify(groupCommandService).delete("inst-1", "group-1", ACTOR);
    }

    @Test
    void crossTenantGroupReadIsRejected() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("group-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Group was not found");
    }

    @Test
    void createRejectsAParentFromAnotherInstitution() {
        when(groupsService.get("parent-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.create(view(null, "parent-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Parent group was not found");
        verify(groupCommandService, never()).create(anyString(), any(), any());
    }

    @Test
    void createDerivesTheCodePathFromTheParent() {
        Groups parent = group("parent-1", "/parent-1/");
        when(groupsService.get("parent-1", "inst-1")).thenReturn(parent);

        service.create(view(null, "parent-1"), currentUser);

        ArgumentCaptor<GroupState> created = ArgumentCaptor.forClass(GroupState.class);
        verify(groupCommandService).create(eq("inst-1"), created.capture(), eq(ACTOR));
        assertThat(created.getValue().parentId()).isEqualTo("parent-1");
        assertThat(created.getValue().codePath())
                .isEqualTo("/parent-1/" + created.getValue().id() + "/");
    }

    @Test
    void updateRejectsMovingAGroupUnderItsOwnDescendant() {
        Groups existing = group("group-1", "/group-1/");
        Groups child = group("child-1", "/group-1/child-1/");
        when(groupsService.get("group-1", "inst-1")).thenReturn(existing);
        when(groupsService.get("child-1", "inst-1")).thenReturn(child);

        assertThatThrownBy(() -> service.update(view("group-1", "child-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("under itself or its descendants");
        verify(groupCommandService, never()).update(anyString(), any(), anyList(), any());
    }

    @Test
    void updateMovesTheGroupAndRebasesDescendants() {
        Groups existing = group("group-1", "/parent-1/group-1/");
        existing.setParentId("parent-1");
        Groups parent = group("parent-2", "/parent-2/");
        Groups child = group("child-1", "/parent-1/group-1/child-1/");
        when(groupsService.get("group-1", "inst-1")).thenReturn(existing);
        when(groupsService.get("parent-2", "inst-1")).thenReturn(parent);
        when(groupTreeRepository.listByInst("inst-1")).thenReturn(List.of(existing, child));

        service.update(view("group-1", "parent-2"), currentUser);

        ArgumentCaptor<GroupChange> change = ArgumentCaptor.forClass(GroupChange.class);
        ArgumentCaptor<List<GroupChange>> descendants = changesCaptor();
        verify(groupCommandService).update(eq("inst-1"), change.capture(),
                descendants.capture(), eq(ACTOR));
        assertThat(change.getValue().previous().codePath()).isEqualTo("/parent-1/group-1/");
        assertThat(change.getValue().updated().parentId()).isEqualTo("parent-2");
        assertThat(change.getValue().updated().codePath()).isEqualTo("/parent-2/group-1/");
        assertThat(descendants.getValue()).singleElement().satisfies(descendant -> {
            assertThat(descendant.updated().id()).isEqualTo("child-1");
            assertThat(descendant.previous().codePath())
                    .isEqualTo("/parent-1/group-1/child-1/");
            assertThat(descendant.updated().codePath())
                    .isEqualTo("/parent-2/group-1/child-1/");
        });
    }

    @Test
    void updateKeepsStoredValuesForFieldsTheRequestOmits() {
        Groups existing = group("group-1", "/group-1/");
        existing.setGroupCode("stored-code");
        existing.setGroupName("Stored name");
        existing.setDescription("Stored description");
        when(groupsService.get("group-1", "inst-1")).thenReturn(existing);

        service.update(new GroupView("group-1", null, null, null, null, 0, null, null, null,
                null, null, 0, null, null, null, null, null), currentUser);

        ArgumentCaptor<GroupChange> change = ArgumentCaptor.forClass(GroupChange.class);
        verify(groupCommandService).update(eq("inst-1"), change.capture(), anyList(), eq(ACTOR));
        assertThat(change.getValue().updated().groupCode()).isEqualTo("stored-code");
        assertThat(change.getValue().updated().groupName()).isEqualTo("Stored name");
        assertThat(change.getValue().updated().description()).isEqualTo("Stored description");
        assertThat(change.getValue().updated().codePath()).isEqualTo("/group-1/");
        assertThat(change.getValue().updated().status()).isEqualTo(1);
    }

    @Test
    void updateWithoutParentIdKeepsTheStoredParentAndPath() {
        Groups existing = group("group-1", "/parent-1/group-1/");
        existing.setParentId("parent-1");
        when(groupsService.get("group-1", "inst-1")).thenReturn(existing);
        when(groupsService.get("parent-1", "inst-1")).thenReturn(group("parent-1", "/parent-1/"));

        service.update(new GroupView("group-1", null, "Renamed", null, null, 0, null, null,
                null, null, null, 0, null, null, null, null, null), currentUser);

        ArgumentCaptor<GroupChange> change = ArgumentCaptor.forClass(GroupChange.class);
        ArgumentCaptor<List<GroupChange>> descendants = changesCaptor();
        verify(groupCommandService).update(eq("inst-1"), change.capture(),
                descendants.capture(), eq(ACTOR));
        assertThat(change.getValue().updated().parentId()).isEqualTo("parent-1");
        assertThat(change.getValue().updated().codePath()).isEqualTo("/parent-1/group-1/");
        assertThat(descendants.getValue()).isEmpty();
        verify(groupTreeRepository, never()).listByInst(anyString());
    }

    @Test
    void updateRebasesOnlyTheGroupsUnderThePreviousPath() {
        Groups existing = group("group-1", "/parent-1/group-1/");
        existing.setParentId("parent-1");
        Groups child = group("child-1", "/parent-1/group-1/child-1/");
        Groups grandchild = group("grandchild-1", "/parent-1/group-1/child-1/grandchild-1/");
        Groups sibling = group("sibling-1", "/parent-1/sibling-1/");
        when(groupsService.get("group-1", "inst-1")).thenReturn(existing);
        when(groupsService.get("parent-2", "inst-1")).thenReturn(group("parent-2", "/parent-2/"));
        when(groupTreeRepository.listByInst("inst-1"))
                .thenReturn(List.of(existing, child, grandchild, sibling));

        service.update(view("group-1", "parent-2"), currentUser);

        ArgumentCaptor<List<GroupChange>> descendants = changesCaptor();
        verify(groupCommandService).update(eq("inst-1"), any(GroupChange.class),
                descendants.capture(), eq(ACTOR));
        assertThat(descendants.getValue()).extracting(change -> change.updated().id())
                .containsExactly("child-1", "grandchild-1");
        assertThat(descendants.getValue()).extracting(change -> change.updated().codePath())
                .containsExactly("/parent-2/group-1/child-1/",
                        "/parent-2/group-1/child-1/grandchild-1/");
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<GroupChange>> changesCaptor() {
        return (ArgumentCaptor<List<GroupChange>>) (ArgumentCaptor<?>) ArgumentCaptor
                .forClass(List.class);
    }

    private static Groups group(String id, String codePath) {
        Groups group = new Groups();
        group.setId(id);
        group.setGroupCode("code-" + id);
        group.setGroupName("Group " + id);
        group.setCategory(Groups.Category.STATIC);
        group.setCodePath(codePath);
        group.setStatus(1);
        return group;
    }

    private static GroupView view(String id, String parentId) {
        return new GroupView(id, null, "Team", null, null, 0, null, null, null, null, null,
                0, null, null, null, parentId, null);
    }
}
