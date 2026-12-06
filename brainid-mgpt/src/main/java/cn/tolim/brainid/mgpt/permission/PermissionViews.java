package cn.tolim.brainid.mgpt.permission;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Date;
import java.util.List;

public final class PermissionViews {

    private PermissionViews() {
    }

    public record PermissionView(
            String id,
            String appId,
            String groupId,
            String resourceId,
            int status,
            String instId,
            String instName) {
    }

    public record PermissionRequest(
            String appId,
            String groupId,
            String resourceId) {
    }

    public record PermissionRoleView(
            String id,
            String appId,
            String roleId,
            String resourceId,
            int status,
            String createdBy,
            String createdDate,
            String instId,
            String instName) {
    }

    public record PermissionRoleRequest(
            String appId,
            String roleId,
            String resourceId) {
    }

    public record ResourceView(
            String id,
            String resourceName,
            String resourceType,
            String resourceIcon,
            String resourceStyle,
            String resourceUrl,
            String resourceAction,
            String permission,
            String appId,
            String appName,
            String parentId,
            String parentName,
            String status,
            String description,
            String createdBy,
            Date createdDate,
            String modifiedBy,
            Date modifiedDate,
            String instId,
            String instName) {
    }

    public record ResourceQuery(
            String id,
            String resourceName,
            String resourceType,
            String appId,
            String appName,
            String parentId,
            String parentName,
            String status,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record RoleMemberView(
            String id,
            String roleId,
            String roleName,
            String category,
            String memberId,
            String memberName,
            String type,
            String username,
            String createdBy,
            String instId,
            String instName) {
    }

    public record RoleMemberQuery(
            String id,
            String roleId,
            String roleName,
            String category,
            String memberId,
            String memberName,
            String type,
            String username,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record RoleMemberRequest(
            String id,
            String roleId,
            String roleName,
            String memberId,
            String memberName,
            String type,
            String username) {
    }

    public record RoleView(
            String id,
            String roleCode,
            String roleName,
            String category,
            String orgIdsList,
            int isdefault,
            String description,
            int status,
            String appId,
            List<String> orgIds,
            String createdBy,
            Date createdDate,
            String modifiedBy,
            Date modifiedDate,
            String instId,
            String instName,
            String parentId,
            String codePath) {
    }

    public record RoleChainView(
            RoleView role,
            List<RoleView> ancestors) {
    }

    public record RoleQuery(
            String id,
            String roleCode,
            String roleName,
            String category,
            String orgIdsList,
            Integer isdefault,
            String description,
            Integer status,
            String appId,
            List<String> orgIds,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record TreeNodeView(
            String key,
            String code,
            String title,
            String codePath,
            String namePath,
            String parentKey,
            String parentCode,
            String parentTitle,
            boolean expanded,
            @JsonProperty("leaf") boolean isLeaf,
            ResourceView attrs) {
    }

    public record TreeAttributesView(
            TreeNodeView rootNode,
            List<TreeNodeView> nodes,
            int nodeCount) {
    }
}
