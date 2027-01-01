use std::sync::{Arc, OnceLock};

use brainid_communal::entity::account::row::UserRow;
use brainid_communal::entity::account::{
    OrganizationEntity, OrganizationMemberEntity, UserDetailEntity, UserEntity, UserGroupEntity,
};
use brainid_communal::enums::UserStatus;
use brainid_communal::enums::account::OrganizationType;
use brainid_support::constant::ROOT_NODE;
use brainid_support::enums::BaseEnum;
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::security::userdetails::UserType;
use brainid_support::util::phone::{get_phone_area_code, get_phone_number};
use chrono::{NaiveDate, NaiveDateTime};
use tokio::sync::Semaphore;

use crate::models::account::{
    OrganizationChildResult, OrganizationCreateParam, OrganizationResult, OrganizationRootResult,
    OrganizationUpdateParam, SearchOrganizationTreeResult, UserCreateParam, UserGroupListResult,
    UserGroupMemberListResult, UserListResult, UserResult, UserUpdateParam,
};
use crate::password::Argon2PasswordEncoder;

pub const DEFAULT_EXPIRE_DATE: (i32, u32, u32) = (2116, 12, 31);

const MAX_PASSWORD_HASH_CONCURRENCY: usize = 16;
static PASSWORD_HASH_SEMAPHORE: OnceLock<Arc<Semaphore>> = OnceLock::new();

fn password_hash_concurrency_limit() -> usize {
    std::thread::available_parallelism()
        .map(|count| count.get().saturating_mul(2))
        .unwrap_or(2)
        .clamp(2, MAX_PASSWORD_HASH_CONCURRENCY)
}

fn password_hash_semaphore() -> &'static Arc<Semaphore> {
    PASSWORD_HASH_SEMAPHORE
        .get_or_init(|| Arc::new(Semaphore::new(password_hash_concurrency_limit())))
}

/// Runs CPU-heavy password hashing/verification on the blocking pool, bounded by
/// a process-wide semaphore so concurrent Argon2 calls cannot exhaust Tokio workers.
pub async fn run_password_hash_cpu<F, T>(operation: F) -> Result<T, BrainIdException>
where
    F: FnOnce() -> T + Send + 'static,
    T: Send + 'static,
{
    let permit = password_hash_semaphore()
        .clone()
        .acquire_owned()
        .await
        .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.common.operation_failed")))?;
    tokio::task::spawn_blocking(move || {
        let _permit = permit;
        operation()
    })
    .await
    .map_err(|_| BrainIdException::new(Messages::get0("error.mgt.common.operation_failed")))
}

pub async fn encode_password_blocking(raw_password: String) -> Result<String, BrainIdException> {
    run_password_hash_cpu(move || Argon2PasswordEncoder.encode(&raw_password)).await?
}

pub async fn matches_password_blocking(raw_password: String, encoded_password: String) -> bool {
    run_password_hash_cpu(move || Argon2PasswordEncoder.matches(&raw_password, &encoded_password))
        .await
        .unwrap_or(false)
}

fn non_empty(value: Option<&str>) -> bool {
    value.is_some_and(|text| !text.is_empty())
}

pub fn user_type_name(user: &UserEntity) -> Option<String> {
    user.user_type.as_ref().map(|value| value.r#type.clone())
}

pub fn user_status_code(user: &UserEntity) -> Option<String> {
    user.status.map(|value| value.code_str().to_string())
}

pub fn user_result(user: &UserEntity, detail: Option<&UserDetailEntity>) -> UserResult {
    UserResult {
        id: user.base.id.clone(),
        username: user.username.clone(),
        user_type: user_type_name(user),
        email: user.email.clone(),
        phone: None,
        avatar: user.avatar.clone(),
        status: user_status_code(user),
        full_name: user.full_name.clone(),
        nick_name: user.nick_name.clone(),
        id_card: detail.and_then(|value| value.id_card.clone()),
        address: detail.and_then(|value| value.address.clone()),
        auth_total: Some(user.auth_total.unwrap_or(0).to_string()),
        last_auth_ip: user.last_auth_ip.clone(),
        last_auth_time: user.last_auth_time,
        data_origin: user.data_origin.clone(),
        phone_verified: user.phone_verified,
        email_verified: user.email_verified,
        external_id: user.external_id.clone(),
        expire_date: user.expire_date,
        create_time: user.base.create_time,
        update_time: user.base.update_time,
        remark: user.base.remark.clone(),
        custom_fields: Some(brainid_core::custom_field::parse_custom_fields(
            user.expand.as_deref(),
        )),
        positions: None,
    }
}

pub fn formatted_phone(area_code: Option<&str>, phone: Option<&str>) -> Option<String> {
    let phone = phone.filter(|value| !value.is_empty())?;
    match area_code.filter(|value| !value.is_empty()) {
        Some(area) => Some(format!("+{}{}", area.trim_start_matches('+'), phone)),
        None => Some(format!("+{phone}")),
    }
}

pub fn get_user_result(user: &UserEntity, detail: Option<&UserDetailEntity>) -> UserResult {
    let mut result = user_result(user, detail);
    if non_empty(user.phone.as_deref()) {
        result.phone = formatted_phone(user.phone_area_code.as_deref(), user.phone.as_deref());
    }
    result
}

pub fn user_list_result(po: &UserRow) -> UserListResult {
    let user = &po.entity;
    let phone = if non_empty(user.phone.as_deref()) {
        Some(format!(
            "{}{}",
            user.phone_area_code
                .as_deref()
                .filter(|value| !value.is_empty())
                .map(|area| format!("+{}", area.trim_start_matches('+')))
                .unwrap_or_default(),
            user.phone.as_deref().unwrap_or_default()
        ))
    } else {
        None
    };
    UserListResult {
        id: user.base.id.clone(),
        username: user.username.clone(),
        user_type: user_type_name(user),
        full_name: user.full_name.clone(),
        email: user.email.clone(),
        phone,
        avatar: Some(user.avatar.clone().unwrap_or_default()),
        status: user_status_code(user),
        email_verified: user.email_verified,
        phone_verified: user.phone_verified,
        auth_total: Some(user.auth_total.unwrap_or(0)),
        data_origin: user.data_origin.clone(),
        last_auth_time: user.last_auth_time,
        org_display_path: po.org_display_path.clone(),

        last_update_password_time: None,
    }
}

pub fn batch_user_result(user: &UserEntity) -> UserResult {
    user_result(user, None)
}

pub fn user_group_list_result(
    entity: &UserGroupEntity,
    refresh_status: &str,
    refresh_error: Option<&str>,
) -> UserGroupListResult {
    let refresh_status = if entity.enabled {
        refresh_status
    } else {
        "idle"
    };
    UserGroupListResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        code: entity.code.clone(),
        remark: entity.base.remark.clone(),
        create_time: entity.base.create_time,
        group_type: entity.group_type.clone(),
        filter_rule: entity.filter_rule.clone(),
        enabled: entity.enabled,
        last_refresh_time: entity.last_refresh_time,
        member_count: entity.member_count,
        refresh_status: refresh_status.to_string(),
        refresh_error: if refresh_status == "failed" {
            refresh_error.map(str::to_string)
        } else {
            None
        },
    }
}

pub fn group_member_result(po: &UserRow) -> UserGroupMemberListResult {
    let user = &po.entity;
    UserGroupMemberListResult {
        id: user.base.id.clone(),
        username: user.username.clone(),
        full_name: user.full_name.clone(),
        email: user.email.clone(),
        phone: user.phone.clone(),
        avatar: user.avatar.clone(),
        org_display_path: po.org_display_path.clone(),
    }
}

pub fn user_create_entity(
    param: &UserCreateParam,
    encoded_password: String,
    now: NaiveDateTime,
) -> Result<UserEntity, BrainIdException> {
    let mut entity = UserEntity {
        username: param.username.clone(),
        user_type: Some(UserType::user()),
        password: Some(encoded_password),
        full_name: param.full_name.clone(),
        nick_name: param.nick_name.clone(),
        status: Some(UserStatus::Enabled),
        data_origin: Some("input".to_string()),
        auth_total: Some(0),
        last_update_password_time: Some(now),
        base: brainid_support::repository::base::BaseEntity {
            remark: param.remark.clone(),
            ..Default::default()
        },
        ..UserEntity::default()
    };
    if non_empty(param.email.as_deref()) {
        entity.email = param.email.clone();
        entity.email_verified = Some(true);
    }
    if non_empty(param.phone.as_deref()) {
        let phone = param.phone.as_deref().unwrap_or_default();
        entity.phone = Some(get_phone_number(phone)?);
        entity.phone_area_code = Some(get_phone_area_code(phone)?);
        entity.phone_verified = Some(true);
    }
    entity.expire_date = Some(
        param
            .expire_date
            .unwrap_or_else(|| NaiveDate::from_ymd_opt(2116, 12, 31).expect("valid date")),
    );
    Ok(entity)
}

pub fn user_update_entity(param: &UserUpdateParam) -> Result<UserEntity, BrainIdException> {
    let mut entity = UserEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: param.id.clone(),
            remark: param.remark.clone(),
            ..Default::default()
        },
        full_name: param.full_name.clone(),
        nick_name: param.nick_name.clone(),
        avatar: param.avatar.clone(),
        status: param.status,
        expire_date: param.expire_date,
        ..UserEntity::default()
    };
    if non_empty(param.email.as_deref()) {
        entity.email = param.email.clone();
        entity.email_verified = Some(true);
    }
    if non_empty(param.phone.as_deref()) {
        let phone = param.phone.as_deref().unwrap_or_default();
        entity.phone = Some(get_phone_number(phone)?);
        entity.phone_area_code = Some(get_phone_area_code(phone)?);
    }
    Ok(entity)
}

pub fn merge_user_update(
    user: &UserEntity,
    param: &UserUpdateParam,
    today: NaiveDate,
) -> Result<UserEntity, BrainIdException> {
    if is_administrator(user) {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.common.operation_failed",
        )));
    }
    let patch = user_update_entity(param)?;
    let mut merged = user.clone();
    if patch.base.remark.is_some() {
        merged.base.remark = patch.base.remark;
    }
    if patch.email.is_some() {
        merged.email = patch.email;
        merged.email_verified = patch.email_verified;
    }
    if patch.phone.is_some() {
        merged.phone = patch.phone;
        merged.phone_area_code = patch.phone_area_code;
    }
    if patch.full_name.is_some() {
        merged.full_name = patch.full_name;
    }
    if patch.nick_name.is_some() {
        merged.nick_name = patch.nick_name;
    }
    if patch.avatar.is_some() {
        merged.avatar = patch.avatar;
    }
    if patch.status.is_some() {
        merged.status = patch.status;
    }
    if patch.expire_date.is_some() {
        merged.expire_date = patch.expire_date;
    }
    if merged.status == Some(UserStatus::ExpiredLocked)
        && merged.expire_date.is_some_and(|date| date > today)
    {
        merged.status = Some(UserStatus::Enabled);
    }
    Ok(merged)
}

pub fn merge_user_detail(detail: &UserDetailEntity, param: &UserUpdateParam) -> UserDetailEntity {
    let mut merged = detail.clone();
    merged.user_id = Some(param.id.clone().unwrap_or_default());
    if param.id_card.is_some() {
        merged.id_card = param.id_card.clone();
    }
    if param.address.is_some() {
        merged.address = param.address.clone();
    }
    merged
}

pub fn organization_create_entity(
    param: &OrganizationCreateParam,
    id: String,
    generated_external_id: String,
    now: NaiveDateTime,
    created_by: Option<String>,
) -> OrganizationEntity {
    OrganizationEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: Some(id),
            create_by: created_by.clone(),
            create_time: Some(now),
            update_by: created_by,
            update_time: Some(now),
            ..Default::default()
        },
        name: param.name.clone(),
        code: param.code.clone(),
        r#type: param.r#type,
        parent_id: Some(
            param
                .parent_id
                .clone()
                .unwrap_or_else(|| ROOT_NODE.to_string()),
        ),
        external_id: Some(param.external_id.clone().unwrap_or(generated_external_id)),
        order: Some(
            param
                .order
                .as_deref()
                .and_then(|value| value.parse::<i64>().ok())
                .unwrap_or(9999),
        ),
        data_origin: Some("input".to_string()),
        leaf: Some(true),
        enabled: Some(true),
        custom_fields: param.custom_fields.clone(),
        ..OrganizationEntity::default()
    }
}

pub fn apply_parent_paths(entity: &mut OrganizationEntity, parent: Option<&OrganizationEntity>) {
    let Some(parent) = parent else {
        return;
    };
    let name = entity.name.clone().unwrap_or_default();
    let id = entity.base.id.clone().unwrap_or_default();
    entity.display_path = Some(match parent.display_path.as_deref() {
        Some(path) if !path.is_empty() => format!("{path}/{name}"),
        _ => format!("/{name}"),
    });
    entity.path = Some(match parent.path.as_deref() {
        Some(path) if !path.is_empty() => format!("{path}/{id}"),
        _ => format!("/{id}"),
    });
}

pub fn organization_update_entity(
    param: &OrganizationUpdateParam,
    previous: &OrganizationEntity,
    now: NaiveDateTime,
    updated_by: Option<String>,
) -> OrganizationEntity {
    let mut entity = previous.clone();
    if let Some(name) = &param.name {
        entity.name = Some(name.clone());
    }
    if let Some(kind) = param.r#type {
        entity.r#type = Some(kind);
    }
    if param.order.is_some() {
        entity.order = param
            .order
            .as_deref()
            .and_then(|value| value.parse::<i64>().ok());
    }
    if let Some(enabled) = param.enabled {
        entity.enabled = Some(enabled);
    }
    if param.custom_fields.is_some() {
        entity.custom_fields = param.custom_fields.clone();
    }
    entity.base.update_time = Some(now);
    entity.base.update_by = updated_by;
    entity
}

pub fn new_display_path(id: &str, name: &str, path: &str, display_path: &str) -> String {
    let path_ids: Vec<&str> = path.split('/').collect();
    let path_names: Vec<&str> = display_path.split('/').collect();
    let mut pairs: Vec<(String, String)> = Vec::new();
    if path_ids.len() == path_names.len() {
        for index in 1..path_names.len() {
            pairs.push((path_ids[index].to_string(), path_names[index].to_string()));
        }
    }
    if let Some(existing) = pairs.iter_mut().find(|(key, _)| key == id) {
        existing.1 = name.to_string();
    } else {
        pairs.push((id.to_string(), name.to_string()));
    }
    pairs
        .into_iter()
        .map(|(_, value)| format!("/{value}"))
        .collect()
}

pub fn update_subtree_display_paths(
    entities: &[OrganizationEntity],
    id: &str,
    new_name: &str,
) -> Vec<OrganizationEntity> {
    let mut result = entities.to_vec();
    for entity in &mut result {
        if entity.base.id.as_deref() == Some(id) {
            if let (Some(path), Some(display_path)) =
                (entity.path.as_deref(), entity.display_path.as_deref())
            {
                entity.display_path = Some(new_display_path(id, new_name, path, display_path));
            }
            break;
        }
    }
    fn visit(nodes: &mut [OrganizationEntity], parent_id: &str, root_id: &str, root_name: &str) {
        let children: Vec<String> = nodes
            .iter()
            .filter(|node| node.parent_id.as_deref() == Some(parent_id))
            .filter_map(|node| node.base.id.clone())
            .collect();
        for child_id in children {
            let Some(index) = nodes
                .iter()
                .position(|node| node.base.id.as_deref() == Some(&child_id))
            else {
                continue;
            };
            let path = nodes[index].path.clone().unwrap_or_default();
            let display_path = nodes[index].display_path.clone().unwrap_or_default();
            nodes[index].display_path =
                Some(new_display_path(root_id, root_name, &path, &display_path));
            let leaf = nodes[index].leaf.unwrap_or(true);
            if !leaf {
                visit(nodes, &child_id, root_id, root_name);
            }
        }
    }
    visit(&mut result, id, id, new_name);
    result
}

pub fn organization_result(entity: &OrganizationEntity) -> OrganizationResult {
    OrganizationResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        display_path: entity.display_path.clone(),
        code: entity.code.clone(),
        order: entity.order.map(|value| value.to_string()),
        r#type: entity.r#type,
        remark: entity.base.remark.clone(),
        custom_fields: Some(entity.custom_fields.clone().unwrap_or_default()),
    }
}

pub fn organization_root_result(entity: &OrganizationEntity) -> OrganizationRootResult {
    OrganizationRootResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        parent_id: entity.parent_id.clone(),
        display_path: entity.display_path.clone(),
        code: entity.code.clone(),
        external_id: entity.external_id.clone(),
        r#type: entity.r#type.map(|kind| kind.desc()),
        data_origin: entity.data_origin.clone(),
        order: entity.order.map(|value| value.to_string()),
        enabled: entity.enabled,
        is_leaf: entity.leaf,
    }
}

pub fn organization_child_result(entity: &OrganizationEntity) -> OrganizationChildResult {
    OrganizationChildResult {
        id: entity.base.id.clone(),
        name: entity.name.clone(),
        parent_id: entity.parent_id.clone(),
        display_path: entity.display_path.clone(),
        code: entity.code.clone(),
        external_id: entity.external_id.clone(),
        r#type: entity.r#type.map(|kind| kind.desc()),
        data_origin: entity.data_origin.clone(),
        order: entity.order.map(|value| value as i32),
        enabled: entity.enabled,
        is_leaf: entity.leaf,
    }
}

pub fn build_organization_tree(
    entities: &[OrganizationEntity],
) -> Vec<SearchOrganizationTreeResult> {
    fn children_of(
        parent_id: Option<&str>,
        entities: &[OrganizationEntity],
        ancestors: &[String],
    ) -> Vec<SearchOrganizationTreeResult> {
        entities
            .iter()
            .filter(|entity| entity.parent_id.as_deref() == parent_id)
            .filter(|entity| {
                entity
                    .base
                    .id
                    .as_deref()
                    .is_none_or(|id| !ancestors.iter().any(|ancestor| ancestor == id))
            })
            .map(|entity| {
                let id = entity.base.id.clone().unwrap_or_default();
                let mut ancestors = ancestors.to_vec();
                ancestors.push(id.clone());
                let children = children_of(Some(&id), entities, &ancestors);
                SearchOrganizationTreeResult {
                    organization: organization_child_result(entity),
                    children: if children.is_empty() {
                        Some(Vec::new())
                    } else {
                        Some(children)
                    },
                }
            })
            .collect()
    }
    children_of(None, entities, &[])
}

pub fn is_self_or_descendant(
    entities: &[OrganizationEntity],
    candidate_id: &str,
    ancestor_id: &str,
) -> bool {
    let mut current = Some(candidate_id.to_string());
    let mut visited = Vec::new();
    while let Some(id) = current {
        if id == ancestor_id {
            return true;
        }
        if visited.iter().any(|visited| visited == &id) {
            return false;
        }
        visited.push(id.clone());
        current = entities
            .iter()
            .find(|entity| entity.base.id.as_deref() == Some(&id))
            .and_then(|entity| entity.parent_id.clone());
    }
    false
}

pub fn move_organization(
    entities: &[OrganizationEntity],
    id: &str,
    new_parent_id: &str,
) -> Result<Vec<OrganizationEntity>, BrainIdException> {
    if id == new_parent_id {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.organization.move_under_itself",
        )));
    }
    let mut entities = entities.to_vec();
    let Some(index) = entities
        .iter()
        .position(|entity| entity.base.id.as_deref() == Some(id))
    else {
        return Ok(entities);
    };
    let Some(parent_index) = entities
        .iter()
        .position(|entity| entity.base.id.as_deref() == Some(new_parent_id))
    else {
        return Ok(entities);
    };
    if is_self_or_descendant(&entities, new_parent_id, id) {
        return Err(BrainIdException::new(Messages::get0(
            "error.mgt.organization.move_under_itself",
        )));
    }
    let old_parent_id = entities[index].parent_id.clone();
    let new_parent_path = entities[parent_index].path.clone().unwrap_or_default();
    let new_parent_display = entities[parent_index]
        .display_path
        .clone()
        .unwrap_or_default();
    if entities[parent_index].leaf.unwrap_or(false) {
        entities[parent_index].leaf = Some(false);
    }
    let name = entities[index].name.clone().unwrap_or_default();
    entities[index].parent_id = Some(new_parent_id.to_string());
    entities[index].path = Some(format!("{new_parent_path}/{id}"));
    entities[index].display_path = Some(format!("{new_parent_display}/{name}"));
    fn update_children(nodes: &mut Vec<OrganizationEntity>, id: &str) {
        let Some(index) = nodes
            .iter()
            .position(|node| node.base.id.as_deref() == Some(id))
        else {
            return;
        };
        let parent_path = nodes[index].path.clone().unwrap_or_default();
        let parent_display = nodes[index].display_path.clone().unwrap_or_default();
        let child_ids: Vec<String> = nodes
            .iter()
            .filter(|node| node.parent_id.as_deref() == Some(id))
            .filter_map(|node| node.base.id.clone())
            .collect();
        for child_id in child_ids {
            let Some(child_index) = nodes
                .iter()
                .position(|node| node.base.id.as_deref() == Some(&child_id))
            else {
                continue;
            };
            let child_name = nodes[child_index].name.clone().unwrap_or_default();
            nodes[child_index].path = Some(format!("{parent_path}/{child_id}"));
            nodes[child_index].display_path = Some(format!("{parent_display}/{child_name}"));
            let leaf = nodes[child_index].leaf.unwrap_or(true);
            if !leaf {
                update_children(nodes, &child_id);
            }
        }
    }
    update_children(&mut entities, id);
    if let Some(old_parent_id) = old_parent_id {
        let still_has_children = entities
            .iter()
            .any(|entity| entity.parent_id.as_deref() == Some(old_parent_id.as_str()));
        if !still_has_children
            && old_parent_id != ROOT_NODE
            && let Some(old_parent) = entities
                .iter_mut()
                .find(|entity| entity.base.id.as_deref() == Some(old_parent_id.as_str()))
        {
            old_parent.leaf = Some(true);
        }
    }
    Ok(entities)
}

pub fn organization_member(organization_id: &str, user_id: &str) -> OrganizationMemberEntity {
    OrganizationMemberEntity {
        org_id: Some(organization_id.to_string()),
        user_id: Some(user_id.to_string()),
        ..OrganizationMemberEntity::default()
    }
}

pub fn is_administrator(entity: &UserEntity) -> bool {
    entity
        .user_type
        .as_ref()
        .is_some_and(|value| value.is_admin())
}

pub fn type_desc(kind: OrganizationType) -> String {
    kind.desc()
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::account::OrganizationType;
    use chrono::NaiveDate;

    use super::*;

    fn date(year: i32, month: u32, day: u32) -> NaiveDate {
        NaiveDate::from_ymd_opt(year, month, day).unwrap()
    }

    fn org(
        id: &str,
        name: &str,
        parent: Option<&str>,
        path: &str,
        display: &str,
    ) -> OrganizationEntity {
        OrganizationEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some(id.to_string()),
                ..Default::default()
            },
            name: Some(name.to_string()),
            parent_id: parent.map(str::to_string),
            path: Some(path.to_string()),
            display_path: Some(display.to_string()),
            leaf: Some(false),
            ..Default::default()
        }
    }

    #[test]
    fn user_result_uses_string_auth_total_and_optional_detail() {
        let user = UserEntity {
            base: brainid_support::repository::base::BaseEntity {
                id: Some("u1".to_string()),
                ..Default::default()
            },
            username: Some("alice".to_string()),
            user_type: Some(UserType::admin()),
            status: Some(UserStatus::Enabled),
            auth_total: None,
            ..Default::default()
        };
        let result = user_result(&user, None);
        assert_eq!(result.auth_total.as_deref(), Some("0"));
        assert_eq!(result.user_type.as_deref(), Some("admin"));
        assert_eq!(result.status.as_deref(), Some("enabled"));
        assert_eq!(result.id_card, None);
    }

    #[test]
    fn get_user_result_formats_phone_with_the_area_code() {
        let user = UserEntity {
            phone: Some("13800138000".to_string()),
            phone_area_code: Some("86".to_string()),
            ..Default::default()
        };
        assert_eq!(
            get_user_result(&user, None).phone.as_deref(),
            Some("+8613800138000")
        );
    }

    #[test]
    fn user_list_result_omits_last_update_password_time_like_legacy_user_po() {
        let user = UserEntity {
            username: Some("alice".to_string()),
            last_update_password_time: Some(date(2026, 12, 22).and_hms_opt(10, 0, 0).unwrap()),
            ..Default::default()
        };
        let result = user_list_result(&UserRow {
            entity: user,
            org_display_path: None,
        });
        assert_eq!(result.last_update_password_time, None);
    }

    #[test]
    fn create_user_applies_defaults_and_splits_phone() {
        let param = UserCreateParam {
            username: Some("alice".to_string()),
            email: Some("a@example.com".to_string()),
            phone: Some("+8613800138000".to_string()),
            full_name: Some("Alice".to_string()),
            ..Default::default()
        };
        let now = date(2026, 1, 1).and_hms_opt(10, 0, 0).unwrap();
        let entity = user_create_entity(&param, "hash".to_string(), now).unwrap();
        assert_eq!(entity.phone.as_deref(), Some("13800138000"));
        assert_eq!(entity.phone_area_code.as_deref(), Some("86"));
        assert_eq!(entity.phone_verified, Some(true));
        assert_eq!(entity.email_verified, Some(true));
        assert_eq!(entity.status, Some(UserStatus::Enabled));
        assert_eq!(entity.expire_date, Some(date(2116, 12, 31)));
        assert_eq!(entity.last_update_password_time, Some(now));
        assert_eq!(entity.data_origin.as_deref(), Some("input"));
    }

    #[test]
    fn update_reenables_expired_locked_user_only_when_expiry_is_in_future() {
        let user = UserEntity {
            status: Some(UserStatus::ExpiredLocked),
            expire_date: Some(date(2027, 1, 1)),
            full_name: Some("Old".to_string()),
            ..Default::default()
        };
        let param = UserUpdateParam {
            id: Some("u1".to_string()),
            full_name: Some("New".to_string()),
            ..Default::default()
        };
        let merged = merge_user_update(&user, &param, date(2026, 12, 22)).unwrap();
        assert_eq!(merged.status, Some(UserStatus::Enabled));
        assert_eq!(merged.full_name.as_deref(), Some("New"));
        let not_reenabled = merge_user_update(&user, &param, date(2028, 1, 1)).unwrap();
        assert_eq!(not_reenabled.status, Some(UserStatus::ExpiredLocked));
    }

    #[test]
    fn user_update_applies_status_field() {
        let user = UserEntity {
            status: Some(UserStatus::Enabled),
            ..Default::default()
        };
        let param = UserUpdateParam {
            status: Some(UserStatus::Disabled),
            full_name: Some("New".to_string()),
            ..Default::default()
        };
        let merged = merge_user_update(&user, &param, date(2026, 12, 22)).unwrap();
        assert_eq!(merged.status, Some(UserStatus::Disabled));
        assert_eq!(merged.full_name.as_deref(), Some("New"));
    }

    #[test]
    fn user_update_rejects_administrator_targets() {
        let admin = UserEntity {
            username: Some("parsonbyte".to_string()),
            user_type: Some(UserType::admin()),
            status: Some(UserStatus::Enabled),
            ..Default::default()
        };
        let param = UserUpdateParam {
            id: Some("u1".to_string()),
            full_name: Some("Changed".to_string()),
            status: Some(UserStatus::Disabled),
            ..Default::default()
        };
        let error = merge_user_update(&admin, &param, date(2026, 12, 22)).unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("error.mgt.common.operation_failed")
        );
    }

    #[test]
    fn organization_create_sets_defaults_and_paths() {
        let param = OrganizationCreateParam {
            name: Some("R&D".to_string()),
            parent_id: Some("root".to_string()),
            r#type: Some(OrganizationType::Department),
            ..Default::default()
        };
        let now = date(2026, 12, 22).and_hms_opt(10, 0, 0).unwrap();
        let mut entity = organization_create_entity(
            &param,
            "org-1".to_string(),
            "ext-1".to_string(),
            now,
            Some("admin".to_string()),
        );
        let root = org("root", "BrainID", None, "/root", "/BrainID");
        apply_parent_paths(&mut entity, Some(&root));
        assert_eq!(entity.parent_id.as_deref(), Some("root"));
        assert_eq!(entity.display_path.as_deref(), Some("/BrainID/R&D"));
        assert_eq!(entity.path.as_deref(), Some("/root/org-1"));
        assert_eq!(entity.order, Some(9999));
        assert_eq!(entity.leaf, Some(true));
        assert_eq!(entity.data_origin.as_deref(), Some("input"));
    }

    #[test]
    fn organization_desc_is_ignored_on_create_and_update_like_legacy_converter() {
        let param = OrganizationCreateParam {
            name: Some("R&D".to_string()),
            parent_id: Some("root".to_string()),
            r#type: Some(OrganizationType::Department),
            desc: Some("ignored".to_string()),
            ..Default::default()
        };
        let now = date(2026, 12, 22).and_hms_opt(10, 0, 0).unwrap();
        let entity = organization_create_entity(
            &param,
            "org-1".to_string(),
            "ext-1".to_string(),
            now,
            Some("admin".to_string()),
        );
        assert_eq!(entity.base.remark, None);

        let previous = OrganizationEntity {
            base: brainid_support::repository::base::BaseEntity {
                remark: Some("kept".to_string()),
                ..Default::default()
            },
            ..Default::default()
        };
        let update = OrganizationUpdateParam {
            id: Some("org-1".to_string()),
            name: Some("R&D".to_string()),
            desc: Some("ignored".to_string()),
            ..Default::default()
        };
        let merged = organization_update_entity(&update, &previous, now, Some("admin".to_string()));
        assert_eq!(merged.base.remark.as_deref(), Some("kept"));
    }

    #[test]
    fn display_path_update_replaces_the_renamed_node_only() {
        assert_eq!(
            new_display_path("b", "Beta", "/a/b/c", "/Alpha/Beta/Gamma"),
            "/Alpha/Beta/Gamma"
        );
        assert_eq!(
            new_display_path("b", "Renamed", "/a/b", "/Alpha/Beta"),
            "/Alpha/Renamed"
        );
    }

    #[test]
    fn subtree_display_path_update_walks_children() {
        let mut root = org("a", "Alpha", None, "/a", "/Alpha");
        root.leaf = Some(false);
        let mut child = org("b", "Beta", Some("a"), "/a/b", "/Alpha/Beta");
        child.leaf = Some(false);
        let grandchild = org("c", "Gamma", Some("b"), "/a/b/c", "/Alpha/Beta/Gamma");
        let entities = vec![root, child, grandchild];
        let updated = update_subtree_display_paths(&entities, "a", "Renamed");
        assert_eq!(updated[0].display_path.as_deref(), Some("/Renamed"));
        assert_eq!(updated[1].display_path.as_deref(), Some("/Renamed/Beta"));
        assert_eq!(
            updated[2].display_path.as_deref(),
            Some("/Renamed/Beta/Gamma")
        );
    }

    #[test]
    fn organization_tree_contains_children_in_order() {
        let root = org("a", "Alpha", None, "/a", "/Alpha");
        let child = org("b", "Beta", Some("a"), "/a/b", "/Alpha/Beta");
        let sibling = org("c", "Gamma", None, "/c", "/Gamma");
        let tree = build_organization_tree(&[root, child, sibling]);
        assert_eq!(tree.len(), 2);
        assert_eq!(tree[0].organization.id.as_deref(), Some("a"));
        assert_eq!(
            tree[0].children.as_ref().unwrap()[0]
                .organization
                .id
                .as_deref(),
            Some("b")
        );
    }

    #[test]
    fn move_rejects_moving_under_a_descendant() {
        let root = org("a", "Alpha", None, "/a", "/Alpha");
        let child = org("b", "Beta", Some("a"), "/a/b", "/Alpha/Beta");
        let error = move_organization(&[root, child], "a", "b").unwrap_err();
        assert_eq!(
            error.description(),
            &Messages::get0("error.mgt.organization.move_under_itself")
        );
    }

    #[test]
    fn move_updates_paths_and_parent_leaf_flags() {
        let mut root = org("root", "BrainID", None, "/root", "/BrainID");
        root.leaf = Some(false);
        let mut a = org("a", "Alpha", Some("root"), "/root/a", "/BrainID/Alpha");
        a.leaf = Some(false);
        let b = org("b", "Beta", Some("a"), "/root/a/b", "/BrainID/Alpha/Beta");
        let c = org("c", "Gamma", Some("root"), "/root/c", "/BrainID/Gamma");
        let entities = vec![root, a, b, c];
        let moved = move_organization(&entities, "a", "c").unwrap();
        let index = moved
            .iter()
            .position(|e| e.base.id.as_deref() == Some("a"))
            .unwrap();
        assert_eq!(moved[index].parent_id.as_deref(), Some("c"));
        assert_eq!(moved[index].path.as_deref(), Some("/root/c/a"));
        assert_eq!(
            moved[index].display_path.as_deref(),
            Some("/BrainID/Gamma/Alpha")
        );
        let b_index = moved
            .iter()
            .position(|e| e.base.id.as_deref() == Some("b"))
            .unwrap();
        assert_eq!(moved[b_index].path.as_deref(), Some("/root/c/a/b"));
        assert_eq!(
            moved[b_index].display_path.as_deref(),
            Some("/BrainID/Gamma/Alpha/Beta")
        );
        let root_index = moved
            .iter()
            .position(|e| e.base.id.as_deref() == Some("root"))
            .unwrap();
        assert_eq!(moved[root_index].leaf, Some(false));
    }

    #[test]
    fn user_group_list_result_reports_refresh_failure_only_when_enabled() {
        let dynamic = UserGroupEntity {
            group_type: "dynamic".to_string(),
            enabled: true,
            ..Default::default()
        };
        let failed = user_group_list_result(&dynamic, "failed", Some("boom"));
        assert_eq!(failed.refresh_status, "failed");
        assert_eq!(failed.refresh_error.as_deref(), Some("boom"));

        let pending = user_group_list_result(&dynamic, "pending", Some("stale"));
        assert_eq!(pending.refresh_status, "pending");
        assert_eq!(pending.refresh_error, None);
    }

    #[test]
    fn user_group_list_result_reports_idle_for_disabled_groups() {
        let disabled = UserGroupEntity {
            group_type: "dynamic".to_string(),
            enabled: false,
            ..Default::default()
        };
        let result = user_group_list_result(&disabled, "failed", Some("boom"));
        assert_eq!(result.refresh_status, "idle");
        assert_eq!(result.refresh_error, None);
    }

    #[test]
    fn password_hash_concurrency_is_bounded() {
        let limit = password_hash_concurrency_limit();
        assert!((2..=MAX_PASSWORD_HASH_CONCURRENCY).contains(&limit));
    }

    #[tokio::test(flavor = "current_thread")]
    async fn password_hashing_runs_off_the_async_worker_thread() {
        let caller = std::thread::current().id();
        let observed = run_password_hash_cpu(move || std::thread::current().id())
            .await
            .unwrap();
        assert_ne!(observed, caller);
        let encoded = encode_password_blocking("Correct-passphrase-9".to_string())
            .await
            .unwrap();
        assert!(
            matches_password_blocking("Correct-passphrase-9".to_string(), encoded.clone()).await
        );
        assert!(!matches_password_blocking("wrong-passphrase".to_string(), encoded).await);
    }
}
