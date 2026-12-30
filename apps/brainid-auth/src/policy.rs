use std::collections::{HashMap, HashSet};

use brainid_audit::entity::GeoLocation;
use brainid_communal::entity::authn::{
    AuthenticationPolicyEntity, AuthenticationPolicyRegionEntity, AuthenticationPolicySubjectEntity,
};
use brainid_communal::enums::authn::{
    AuthenticationPolicyEffect, AuthenticationPolicyRegionScope, AuthenticationPolicySubjectType,
    AuthenticationPolicyTimeScope, AuthenticationPolicyUserScope, MfaMethod,
};
use brainid_support::exception::BrainIdException;
use chrono::{DateTime, Utc};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AuthenticationPolicyDecision {
    allowed: bool,
    mfa_required: bool,
    matched_policy_id: Option<String>,
    mfa_methods: Vec<MfaMethod>,
}

impl AuthenticationPolicyDecision {
    pub fn allow() -> Self {
        Self {
            allowed: true,
            mfa_required: false,
            matched_policy_id: None,
            mfa_methods: Vec::new(),
        }
    }

    pub fn deny(policy_id: impl Into<String>) -> Self {
        Self {
            allowed: false,
            mfa_required: false,
            matched_policy_id: Some(policy_id.into()),
            mfa_methods: Vec::new(),
        }
    }

    pub fn allow_with_mfa(policy_id: impl Into<String>) -> Self {
        Self {
            allowed: true,
            mfa_required: true,
            matched_policy_id: Some(policy_id.into()),
            mfa_methods: Vec::new(),
        }
    }

    pub fn allow_with_mfa_methods(
        policy_id: impl Into<String>,
        mfa_methods: Vec<MfaMethod>,
    ) -> Self {
        Self {
            allowed: true,
            mfa_required: true,
            matched_policy_id: Some(policy_id.into()),
            mfa_methods,
        }
    }

    pub fn allowed(&self) -> bool {
        self.allowed
    }

    pub fn mfa_required(&self) -> bool {
        self.mfa_required
    }

    pub fn matched_policy_id(&self) -> Option<&str> {
        self.matched_policy_id.as_deref()
    }

    pub fn mfa_methods(&self) -> &[MfaMethod] {
        &self.mfa_methods
    }
}

pub trait AuthenticationPolicyRepository: Send + Sync {
    fn enabled_policies(&self) -> Result<Vec<AuthenticationPolicyEntity>, BrainIdException>;
    fn subjects(
        &self,
        policy_ids: &[String],
    ) -> Result<Vec<AuthenticationPolicySubjectEntity>, BrainIdException>;
    fn regions(
        &self,
        policy_ids: &[String],
    ) -> Result<Vec<AuthenticationPolicyRegionEntity>, BrainIdException>;
    fn user_group_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException>;
    fn position_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException>;
    fn organization_user_ids(&self, organization_id: &str)
    -> Result<Vec<String>, BrainIdException>;
}

#[derive(Debug, Clone, Default)]
pub struct PolicySnapshot {
    pub policies: Vec<AuthenticationPolicyEntity>,
    pub subjects: Vec<AuthenticationPolicySubjectEntity>,
    pub regions: Vec<AuthenticationPolicyRegionEntity>,
    pub user_groups: HashMap<String, Vec<String>>,
    pub user_positions: HashMap<String, Vec<String>>,
    pub organization_users: HashMap<String, Vec<String>>,
}

impl AuthenticationPolicyRepository for PolicySnapshot {
    fn enabled_policies(&self) -> Result<Vec<AuthenticationPolicyEntity>, BrainIdException> {
        Ok(self.policies.clone())
    }

    fn subjects(
        &self,
        policy_ids: &[String],
    ) -> Result<Vec<AuthenticationPolicySubjectEntity>, BrainIdException> {
        Ok(self
            .subjects
            .iter()
            .filter(|subject| {
                subject
                    .policy_id
                    .as_deref()
                    .is_some_and(|id| policy_ids.iter().any(|policy| policy == id))
            })
            .cloned()
            .collect())
    }

    fn regions(
        &self,
        policy_ids: &[String],
    ) -> Result<Vec<AuthenticationPolicyRegionEntity>, BrainIdException> {
        Ok(self
            .regions
            .iter()
            .filter(|region| {
                region
                    .policy_id
                    .as_deref()
                    .is_some_and(|id| policy_ids.iter().any(|policy| policy == id))
            })
            .cloned()
            .collect())
    }

    fn user_group_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException> {
        Ok(self.user_groups.get(user_id).cloned().unwrap_or_default())
    }

    fn position_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException> {
        Ok(self
            .user_positions
            .get(user_id)
            .cloned()
            .unwrap_or_default())
    }

    fn organization_user_ids(
        &self,
        organization_id: &str,
    ) -> Result<Vec<String>, BrainIdException> {
        Ok(self
            .organization_users
            .get(organization_id)
            .cloned()
            .unwrap_or_default())
    }
}

pub struct AuthenticationPolicyEvaluator<'a> {
    repository: &'a dyn AuthenticationPolicyRepository,
}

impl<'a> AuthenticationPolicyEvaluator<'a> {
    pub fn new(repository: &'a dyn AuthenticationPolicyRepository) -> Self {
        Self { repository }
    }

    pub fn evaluate(
        &self,
        user_id: &str,
        geo_location: Option<&GeoLocation>,
        now: DateTime<Utc>,
    ) -> Result<AuthenticationPolicyDecision, BrainIdException> {
        let policies = self.repository.enabled_policies()?;
        if policies.is_empty() {
            return Ok(AuthenticationPolicyDecision::allow());
        }
        let policy_ids: Vec<String> = policies.iter().map(policy_id).collect();
        let subjects = self.repository.subjects(&policy_ids)?;
        let regions = self.repository.regions(&policy_ids)?;
        let mut subjects_by_policy: HashMap<String, Vec<AuthenticationPolicySubjectEntity>> =
            HashMap::new();
        for subject in subjects {
            if let Some(policy_id) = &subject.policy_id {
                subjects_by_policy
                    .entry(policy_id.clone())
                    .or_default()
                    .push(subject);
            }
        }
        let mut regions_by_policy: HashMap<String, Vec<AuthenticationPolicyRegionEntity>> =
            HashMap::new();
        for region in regions {
            if let Some(policy_id) = &region.policy_id {
                regions_by_policy
                    .entry(policy_id.clone())
                    .or_default()
                    .push(region);
            }
        }
        let mut group_ids: Option<HashSet<String>> = None;
        let mut position_ids: Option<HashSet<String>> = None;
        for policy in &policies {
            let id = policy_id(policy);
            let subjects = subjects_by_policy
                .get(&id)
                .map(Vec::as_slice)
                .unwrap_or(&[]);
            if is_excluded(user_id, subjects) {
                continue;
            }
            if policy.user_scope == Some(AuthenticationPolicyUserScope::Custom) {
                let groups = match &group_ids {
                    Some(groups) => groups,
                    None => {
                        let loaded: HashSet<String> = self
                            .repository
                            .user_group_ids(user_id)?
                            .into_iter()
                            .collect();
                        group_ids = Some(loaded);
                        group_ids.as_ref().expect("just loaded")
                    }
                };
                let positions = match &position_ids {
                    Some(positions) => positions,
                    None => {
                        let loaded: HashSet<String> =
                            self.repository.position_ids(user_id)?.into_iter().collect();
                        position_ids = Some(loaded);
                        position_ids.as_ref().expect("just loaded")
                    }
                };
                if !self.matches_subjects(user_id, groups, positions, policy, subjects)? {
                    continue;
                }
            }
            if !matches_time(policy, now) {
                continue;
            }
            let policy_regions = regions_by_policy.get(&id).map(Vec::as_slice).unwrap_or(&[]);
            if !matches_region(policy, policy_regions, geo_location) {
                continue;
            }
            if policy.effect == Some(AuthenticationPolicyEffect::Deny) {
                return Ok(AuthenticationPolicyDecision::deny(id));
            }
            return Ok(if policy.require_mfa == Some(true) {
                AuthenticationPolicyDecision::allow_with_mfa_methods(id, policy.mfa_methods.clone())
            } else {
                AuthenticationPolicyDecision::allow()
            });
        }
        Ok(AuthenticationPolicyDecision::allow())
    }

    fn matches_subjects(
        &self,
        user_id: &str,
        group_ids: &HashSet<String>,
        position_ids: &HashSet<String>,
        _policy: &AuthenticationPolicyEntity,
        subjects: &[AuthenticationPolicySubjectEntity],
    ) -> Result<bool, BrainIdException> {
        let mut matched_organizations = HashSet::new();
        for subject in subjects {
            if subject.excluded == Some(true) {
                continue;
            }
            let Some(subject_id) = subject.subject_id.as_deref() else {
                continue;
            };
            match subject.subject_type {
                Some(AuthenticationPolicySubjectType::User) => {
                    if user_id == subject_id {
                        return Ok(true);
                    }
                }
                Some(AuthenticationPolicySubjectType::UserGroup) => {
                    if group_ids.contains(subject_id) {
                        return Ok(true);
                    }
                }
                Some(AuthenticationPolicySubjectType::Organization) => {
                    if !matched_organizations.insert(subject_id.to_string()) {
                        continue;
                    }
                    if self
                        .repository
                        .organization_user_ids(subject_id)?
                        .iter()
                        .any(|member| member == user_id)
                    {
                        return Ok(true);
                    }
                }
                Some(AuthenticationPolicySubjectType::Position)
                    if position_ids.contains(subject_id) =>
                {
                    return Ok(true);
                }
                Some(AuthenticationPolicySubjectType::Position) | None => {}
            }
        }
        Ok(false)
    }
}

fn policy_id(policy: &AuthenticationPolicyEntity) -> String {
    policy.base.id.clone().unwrap_or_default()
}

fn is_excluded(user_id: &str, subjects: &[AuthenticationPolicySubjectEntity]) -> bool {
    subjects.iter().any(|subject| {
        subject.excluded == Some(true)
            && subject.subject_type == Some(AuthenticationPolicySubjectType::User)
            && subject.subject_id.as_deref() == Some(user_id)
    })
}

fn matches_time(policy: &AuthenticationPolicyEntity, now: DateTime<Utc>) -> bool {
    if policy.time_scope == Some(AuthenticationPolicyTimeScope::Unlimited) {
        return true;
    }
    match (policy.start_time, policy.end_time) {
        (Some(start), Some(end)) => now >= start && now < end,
        _ => false,
    }
}

fn matches_region(
    policy: &AuthenticationPolicyEntity,
    regions: &[AuthenticationPolicyRegionEntity],
    geo_location: Option<&GeoLocation>,
) -> bool {
    let scope = policy.region_scope;
    if scope == Some(AuthenticationPolicyRegionScope::Unlimited) {
        return true;
    }
    let province_code = geo_location
        .and_then(|location| location.province_code.as_deref())
        .filter(|code| !code.trim().is_empty());
    let inside = province_code.is_some_and(|province_code| {
        regions
            .iter()
            .any(|region| region.region_code.as_deref() == Some(province_code))
    });
    if scope == Some(AuthenticationPolicyRegionScope::Inside) {
        inside
    } else {
        !inside
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use brainid_communal::entity::authn::{
        AuthenticationPolicyEntity, AuthenticationPolicyRegionEntity,
        AuthenticationPolicySubjectEntity,
    };
    use brainid_communal::enums::authn::{
        AuthenticationPolicyEffect, AuthenticationPolicyRegionScope,
        AuthenticationPolicySubjectType, AuthenticationPolicyTimeScope,
        AuthenticationPolicyUserScope, MfaMethod,
    };
    use brainid_support::repository::base::BaseEntity;
    use chrono::TimeZone;

    use super::*;

    const NOW: &str = "2026-01-01T12:00:00Z";

    fn now() -> DateTime<Utc> {
        DateTime::parse_from_rfc3339(NOW)
            .unwrap()
            .with_timezone(&Utc)
    }

    #[derive(Default)]
    struct RecordingRepository {
        snapshot: PolicySnapshot,
        subject_calls: Mutex<u32>,
        group_calls: Mutex<u32>,
    }

    impl AuthenticationPolicyRepository for RecordingRepository {
        fn enabled_policies(&self) -> Result<Vec<AuthenticationPolicyEntity>, BrainIdException> {
            self.snapshot.enabled_policies()
        }
        fn subjects(
            &self,
            ids: &[String],
        ) -> Result<Vec<AuthenticationPolicySubjectEntity>, BrainIdException> {
            *self.subject_calls.lock().unwrap() += 1;
            self.snapshot.subjects(ids)
        }
        fn regions(
            &self,
            ids: &[String],
        ) -> Result<Vec<AuthenticationPolicyRegionEntity>, BrainIdException> {
            self.snapshot.regions(ids)
        }
        fn user_group_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException> {
            *self.group_calls.lock().unwrap() += 1;
            self.snapshot.user_group_ids(user_id)
        }
        fn position_ids(&self, user_id: &str) -> Result<Vec<String>, BrainIdException> {
            self.snapshot.position_ids(user_id)
        }
        fn organization_user_ids(
            &self,
            organization_id: &str,
        ) -> Result<Vec<String>, BrainIdException> {
            self.snapshot.organization_user_ids(organization_id)
        }
    }

    fn policy(id: &str, effect: AuthenticationPolicyEffect) -> AuthenticationPolicyEntity {
        AuthenticationPolicyEntity {
            base: BaseEntity {
                id: Some(id.to_string()),
                ..BaseEntity::default()
            },
            effect: Some(effect),
            user_scope: Some(AuthenticationPolicyUserScope::AllUsers),
            time_scope: Some(AuthenticationPolicyTimeScope::Unlimited),
            region_scope: Some(AuthenticationPolicyRegionScope::Unlimited),
            require_mfa: Some(false),
            priority: Some(1),
            ..AuthenticationPolicyEntity::default()
        }
    }

    fn subject(
        policy_id: &str,
        subject_type: AuthenticationPolicySubjectType,
        id: &str,
    ) -> AuthenticationPolicySubjectEntity {
        AuthenticationPolicySubjectEntity {
            base: BaseEntity::default(),
            policy_id: Some(policy_id.to_string()),
            subject_type: Some(subject_type),
            subject_id: Some(id.to_string()),
            excluded: Some(false),
        }
    }

    fn location(province_code: &str) -> GeoLocation {
        GeoLocation {
            ip: Some("1.2.3.4".to_string()),
            province_code: Some(province_code.to_string()),
            ..GeoLocation::default()
        }
    }

    #[test]
    fn allows_login_when_no_enabled_policy_exists() {
        let repository = RecordingRepository::default();
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(!decision.mfa_required());
        assert!(decision.matched_policy_id().is_none());
        assert_eq!(*repository.subject_calls.lock().unwrap(), 0);
    }

    #[test]
    fn uses_the_first_matching_policy_by_priority() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![
            policy("deny-policy", AuthenticationPolicyEffect::Deny),
            policy("allow-policy", AuthenticationPolicyEffect::Allow),
        ];
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(!decision.allowed());
        assert_eq!(decision.matched_policy_id(), Some("deny-policy"));
    }

    #[test]
    fn skips_a_policy_for_an_excluded_user_and_falls_through() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![
            policy("deny-policy", AuthenticationPolicyEffect::Deny),
            AuthenticationPolicyEntity {
                require_mfa: Some(true),
                ..policy("allow-mfa", AuthenticationPolicyEffect::Allow)
            },
        ];
        let mut excluded = subject(
            "deny-policy",
            AuthenticationPolicySubjectType::User,
            "user-1",
        );
        excluded.excluded = Some(true);
        repository.snapshot.subjects.push(excluded);
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(decision.mfa_required());
        assert_eq!(decision.matched_policy_id(), Some("allow-mfa"));
    }

    #[test]
    fn matches_custom_user_scope_through_user_group_membership() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            user_scope: Some(AuthenticationPolicyUserScope::Custom),
            require_mfa: Some(true),
            ..policy("group-mfa", AuthenticationPolicyEffect::Allow)
        }];
        repository.snapshot.subjects.push(subject(
            "group-mfa",
            AuthenticationPolicySubjectType::UserGroup,
            "g1",
        ));
        repository
            .snapshot
            .user_groups
            .insert("user-1".into(), vec!["g1".into()]);
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(decision.mfa_required());
        assert_eq!(*repository.group_calls.lock().unwrap(), 1);
    }

    #[test]
    fn dynamic_group_membership_matches_a_policy_until_the_member_is_removed() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            user_scope: Some(AuthenticationPolicyUserScope::Custom),
            ..policy("dynamic-group-deny", AuthenticationPolicyEffect::Deny)
        }];
        repository.snapshot.subjects.push(subject(
            "dynamic-group-deny",
            AuthenticationPolicySubjectType::UserGroup,
            "dynamic-group-1",
        ));
        repository
            .snapshot
            .user_groups
            .insert("user-1".into(), vec!["dynamic-group-1".into()]);

        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let matched = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(!matched.allowed());
        assert_eq!(matched.matched_policy_id(), Some("dynamic-group-deny"));

        repository.snapshot.user_groups.remove("user-1");
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let unmatched = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(unmatched.allowed());
        assert!(unmatched.matched_policy_id().is_none());
    }

    #[test]
    fn matches_an_organization_policy_including_descendants_through_the_repository() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            user_scope: Some(AuthenticationPolicyUserScope::Custom),
            ..policy("org-deny", AuthenticationPolicyEffect::Deny)
        }];
        repository.snapshot.subjects.push(subject(
            "org-deny",
            AuthenticationPolicySubjectType::Organization,
            "org-1",
        ));
        repository
            .snapshot
            .organization_users
            .insert("org-1".into(), vec!["user-1".into()]);
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(!decision.allowed());
        assert_eq!(decision.matched_policy_id(), Some("org-deny"));
    }

    #[test]
    fn matches_a_position_policy_through_user_positions() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            user_scope: Some(AuthenticationPolicyUserScope::Custom),
            ..policy("position-deny", AuthenticationPolicyEffect::Deny)
        }];
        repository.snapshot.subjects.push(subject(
            "position-deny",
            AuthenticationPolicySubjectType::Position,
            "position-1",
        ));
        repository
            .snapshot
            .user_positions
            .insert("user-1".into(), vec!["position-1".into()]);
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(!decision.allowed());
        assert_eq!(decision.matched_policy_id(), Some("position-deny"));

        repository.snapshot.user_positions.remove("user-1");
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(decision.matched_policy_id().is_none());
    }

    #[test]
    fn only_applies_a_custom_time_range_with_inclusive_start_and_exclusive_end() {
        let start = Utc.with_ymd_and_hms(2026, 1, 1, 0, 0, 0).unwrap();
        let end = Utc.with_ymd_and_hms(2026, 1, 2, 0, 0, 0).unwrap();
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            time_scope: Some(AuthenticationPolicyTimeScope::Custom),
            start_time: Some(start),
            end_time: Some(end),
            require_mfa: Some(true),
            ..policy("time-mfa", AuthenticationPolicyEffect::Allow)
        }];
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        assert!(
            evaluator
                .evaluate("user-1", Some(&location("110000")), now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            !evaluator
                .evaluate("user-1", Some(&location("110000")), end)
                .unwrap()
                .mfa_required()
        );
    }

    #[test]
    fn applies_region_scope_and_treats_unknown_location_as_outside() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            region_scope: Some(AuthenticationPolicyRegionScope::Inside),
            require_mfa: Some(true),
            ..policy("region-mfa", AuthenticationPolicyEffect::Allow)
        }];
        repository
            .snapshot
            .regions
            .push(AuthenticationPolicyRegionEntity {
                base: BaseEntity::default(),
                policy_id: Some("region-mfa".into()),
                region_code: Some("220000".into()),
            });
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        assert!(
            evaluator
                .evaluate("user-1", Some(&location("220000")), now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            !evaluator
                .evaluate("user-1", Some(&location("110000")), now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            !evaluator
                .evaluate("user-1", None, now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            !evaluator
                .evaluate(
                    "user-1",
                    Some(&GeoLocation {
                        ip: Some("2001:db8::1".to_string()),
                        province_code: None,
                        ..GeoLocation::default()
                    }),
                    now(),
                )
                .unwrap()
                .mfa_required()
        );

        repository.snapshot.policies[0].region_scope =
            Some(AuthenticationPolicyRegionScope::Outside);
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        assert!(
            evaluator
                .evaluate("user-1", Some(&location("110000")), now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            !evaluator
                .evaluate("user-1", Some(&location("220000")), now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            evaluator
                .evaluate("user-1", None, now())
                .unwrap()
                .mfa_required()
        );
        assert!(
            evaluator
                .evaluate(
                    "user-1",
                    Some(&GeoLocation {
                        ip: Some("2001:db8::1".to_string()),
                        province_code: None,
                        ..GeoLocation::default()
                    }),
                    now(),
                )
                .unwrap()
                .mfa_required()
        );
    }

    #[test]
    fn propagates_mfa_methods_from_the_matched_policy() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            require_mfa: Some(true),
            mfa_methods: vec![MfaMethod::Email, MfaMethod::Otp],
            ..policy("restricted-mfa", AuthenticationPolicyEffect::Allow)
        }];
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(decision.mfa_required());
        assert_eq!(decision.matched_policy_id(), Some("restricted-mfa"));
        assert_eq!(decision.mfa_methods(), &[MfaMethod::Email, MfaMethod::Otp]);
    }

    #[test]
    fn allows_any_enabled_mfa_method_when_the_matched_policy_lists_none() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            require_mfa: Some(true),
            mfa_methods: Vec::new(),
            ..policy("unrestricted-mfa", AuthenticationPolicyEffect::Allow)
        }];
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(decision.mfa_required());
        assert!(decision.mfa_methods().is_empty());
    }

    #[test]
    fn ignores_stored_mfa_methods_when_the_matched_policy_does_not_require_mfa() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            require_mfa: Some(false),
            mfa_methods: vec![MfaMethod::Otp],
            ..policy("allow-policy", AuthenticationPolicyEffect::Allow)
        }];
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator
            .evaluate("user-1", Some(&location("110000")), now())
            .unwrap();
        assert!(decision.allowed());
        assert!(!decision.mfa_required());
        assert!(decision.mfa_methods().is_empty());
    }

    #[test]
    fn denies_an_unknown_region_for_an_outside_deny_policy() {
        let mut repository = RecordingRepository::default();
        repository.snapshot.policies = vec![AuthenticationPolicyEntity {
            region_scope: Some(AuthenticationPolicyRegionScope::Outside),
            ..policy("outside-deny", AuthenticationPolicyEffect::Deny)
        }];
        repository
            .snapshot
            .regions
            .push(AuthenticationPolicyRegionEntity {
                base: BaseEntity::default(),
                policy_id: Some("outside-deny".into()),
                region_code: Some("220000".into()),
            });
        let evaluator = AuthenticationPolicyEvaluator::new(&repository);
        let decision = evaluator.evaluate("user-1", None, now()).unwrap();
        assert!(!decision.allowed());
        assert_eq!(decision.matched_policy_id(), Some("outside-deny"));
    }
}
