package cn.tolim.brainid.mgpt.quickaction;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QuickActionApplicationServiceTest {

    private QuickActionStore store;
    private QuickActionApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        store = mock(QuickActionStore.class);
        service = new QuickActionApplicationService(store);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createAppendsTheActionAndNormalizesItsFields() {
        when(store.maxSortIndex("inst-1", "admin-1")).thenReturn(4);
        when(store.insert(any(QuickAction.class))).thenAnswer(invocation -> {
            QuickAction action = invocation.getArgument(0);
            return new QuickAction("quick-1", action.instId(), action.userId(), action.label(),
                    action.description(), action.icon(), action.target(), action.type(),
                    action.sortIndex(), action.createdBy(), action.createdDate(),
                    action.modifiedBy(), action.modifiedDate());
        });

        QuickActionViews.QuickActionView created = service.create(new QuickActionViews.QuickActionRequest(
                "  Users  ", "  Manage users  ", "users", "/users/list",
                QuickActionType.INTERNAL, null), currentUser);

        ArgumentCaptor<QuickAction> captor = ArgumentCaptor.forClass(QuickAction.class);
        verify(store).insert(captor.capture());
        QuickAction persisted = captor.getValue();
        assertThat(persisted.label()).isEqualTo("Users");
        assertThat(persisted.description()).isEqualTo("Manage users");
        assertThat(persisted.sortIndex()).isEqualTo(5);
        assertThat(persisted.instId()).isEqualTo("inst-1");
        assertThat(persisted.userId()).isEqualTo("admin-1");
        assertThat(persisted.createdBy()).isEqualTo("admin");
        assertThat(created.id()).isEqualTo("quick-1");
    }

    @Test
    void createRejectsAnInternalTargetThatCouldLeaveTheConsole() {
        assertThatThrownBy(() -> service.create(new QuickActionViews.QuickActionRequest(
                "Users", null, "users", "//evil.example.com", QuickActionType.INTERNAL, null),
                currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("absolute console path");
        verifyNoInteractions(store);
    }

    @Test
    void createRejectsAnExternalTargetWithAnUnsupportedScheme() {
        assertThatThrownBy(() -> service.create(new QuickActionViews.QuickActionRequest(
                "Docs", null, "external", "javascript:alert(1)", QuickActionType.EXTERNAL, null),
                currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("http(s) URL");
        verifyNoInteractions(store);
    }

    @Test
    void updateOfAnActionOwnedByAnotherUserIsNotFound() {
        when(store.find("quick-1", "inst-1", "admin-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update("quick-1",
                new QuickActionViews.QuickActionRequest("Users", null, "users", "/users/list",
                        QuickActionType.INTERNAL, null), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Quick action was not found");

        verify(store, never()).update(any(QuickAction.class));
    }

    @Test
    void fetchReturnsPageMetadataAndViews() {
        when(store.page("inst-1", "admin-1", 20, 0)).thenReturn(List.of(
                action("quick-1", "Users", 0),
                action("quick-2", "Docs", 1)));
        when(store.count("inst-1", "admin-1")).thenReturn(2L);

        PageResult<QuickActionViews.QuickActionView> page = service.fetch(1, 20, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.records()).isEqualTo(2);
        assertThat(page.totalPage()).isEqualTo(1);
        assertThat(page.rows()).extracting(QuickActionViews.QuickActionView::label)
                .containsExactly("Users", "Docs");
    }

    private static QuickAction action(String id, String label, int sortIndex) {
        return new QuickAction(id, "inst-1", "admin-1", label, null, "users", "/users/list",
                QuickActionType.INTERNAL, sortIndex, "admin", Instant.parse("2026-01-01T00:00:00Z"),
                null, null);
    }
}