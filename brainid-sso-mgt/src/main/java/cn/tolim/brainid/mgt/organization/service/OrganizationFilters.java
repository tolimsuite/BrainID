package cn.tolim.brainid.mgt.organization.service;

import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.organization.domain.OrganizationStatus;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;

final class OrganizationFilters {

    private static final Set<String> STATUSES = Set.of("all", "normal", "disabled", "inherit");

    private OrganizationFilters() {
    }

    static Predicate<OrganizationEntity> matcher(
            OrganizationSnapshot snapshot, OrganizationFilter filter) {
        String name = Texts.lowercaseOrNull(filter.name());
        String code = Texts.lowercaseOrNull(filter.code());
        String status = filter.status() == null || filter.status().isBlank()
                ? "all"
                : filter.status().strip().toLowerCase(Locale.ROOT);
        if (!STATUSES.contains(status)) {
            throw invalid("status must be one of all, normal, disabled, inherit");
        }
        return entity -> {
            if (name != null && !entity.getName().toLowerCase(Locale.ROOT).contains(name)) {
                return false;
            }
            if (code != null && !entity.getCode().toLowerCase(Locale.ROOT).contains(code)) {
                return false;
            }
            OrganizationStatus effective = snapshot.effective(entity.getId());
            return switch (status) {
                case "normal" -> effective == OrganizationStatus.NORMAL;
                case "disabled" -> effective == OrganizationStatus.DISABLED;
                case "inherit" -> OrganizationSnapshot.ownStatus(entity) == OrganizationStatus.INHERIT;
                default -> true;
            };
        };
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}