package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;

import java.time.OffsetDateTime;
import java.util.List;

public record AuthorizationSimulationResponse(
        boolean allowed,
        DecisionMode mode,
        Subject subject,
        Application application,
        List<Result> results,
        Version version,
        OffsetDateTime evaluatedAt) {

    public static AuthorizationSimulationResponse from(DecisionResult result) {
        return new AuthorizationSimulationResponse(
                result.allowed(),
                result.mode(),
                Subject.from(result),
                Application.from(result),
                result.results().stream().map(Result::from).toList(),
                Version.from(result),
                result.evaluatedAt());
    }

    public record Subject(
            String userId,
            String username,
            String displayName,
            String departmentId,
            String instId) {

        private static Subject from(DecisionResult result) {
            return new Subject(
                    result.subject().userId(),
                    result.subject().username(),
                    result.subject().displayName(),
                    result.subject().departmentId(),
                    result.subject().instId());
        }
    }

    public record Application(String appId, String appName, AccessMode accessMode) {

        private static Application from(DecisionResult result) {
            return new Application(
                    result.application().appId(),
                    result.application().appName(),
                    result.application().accessMode());
        }
    }

    public record Result(
            String code,
            boolean allowed,
            List<DecisionReason> reasons,
            List<Source> sources,
            DataObligation data) {

        private static Result from(
                cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult result) {
            return new Result(
                    result.code(),
                    result.allowed(),
                    result.reasons(),
                    result.sources().stream().map(Source::from).toList(),
                    result.data() == null ? null : DataObligation.from(result.data()));
        }
    }

    public record Source(SourceType type, String id, String code, String name) {

        private static Source from(
                cn.tolim.brainid.communal.data.authz.decision.GrantSource source) {
            return new Source(source.type(), source.id(), source.code(), source.name());
        }
    }

    public record DataObligation(
            String dataset,
            DataScope scope,
            RowFilter rowFilter,
            List<ColumnMask> columnMasks) {

        private static DataObligation from(
                cn.tolim.brainid.communal.data.authz.decision.DataObligation data) {
            return new DataObligation(
                    data.dataset(),
                    data.scope(),
                    data.rowFilter() == null ? null : RowFilter.from(data.rowFilter()),
                    data.columnMasks().stream().map(ColumnMask::from).toList());
        }
    }

    public record RowFilter(
            List<RowFilter> all,
            List<RowFilter> any,
            String field,
            FilterOperator op,
            List<String> values) {

        private static RowFilter from(
                cn.tolim.brainid.communal.data.authz.decision.RowFilterNode node) {
            return new RowFilter(
                    node.all() == null
                            ? null
                            : node.all().stream().map(RowFilter::from).toList(),
                    node.any() == null
                            ? null
                            : node.any().stream().map(RowFilter::from).toList(),
                    node.field(),
                    node.op(),
                    node.values() == null
                            ? null
                            : node.values().stream()
                                    .map(value -> value.value())
                                    .toList());
        }
    }

    public record ColumnMask(
            String column,
            ColumnMaskStrategy strategy,
            Integer keepPrefix,
            Integer keepSuffix,
            String mask) {

        private static ColumnMask from(
                cn.tolim.brainid.communal.data.authz.decision.ColumnMask columnMask) {
            return new ColumnMask(
                    columnMask.column(),
                    columnMask.strategy(),
                    columnMask.keepPrefix(),
                    columnMask.keepSuffix(),
                    columnMask.mask());
        }
    }

    public record Version(long tenant, long app) {

        private static Version from(DecisionResult result) {
            return new Version(result.version().tenant(), result.version().app());
        }
    }
}
