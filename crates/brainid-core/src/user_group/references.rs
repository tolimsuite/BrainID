use std::collections::{BTreeMap, BTreeSet, HashMap, VecDeque};

use sqlx::{PgConnection, Row};

use crate::user_group::GROUP_TYPE_DYNAMIC;
use crate::user_group::error::DynamicGroupError;
use crate::user_group::rule::{GroupRule, RuleField, RuleNode, parse_rule};

const RULE_REFERENCE_LOCK_KEY: i64 = 0x0042_5241_494e_4732;

pub async fn validate_rule_references(
    conn: &mut PgConnection,
    group_id: Option<&str>,
    rule: &GroupRule,
) -> Result<(), DynamicGroupError> {
    sqlx::query("SELECT pg_advisory_xact_lock($1)")
        .bind(RULE_REFERENCE_LOCK_KEY)
        .execute(&mut *conn)
        .await?;
    let references = collect_references(rule);
    if !references.is_empty() {
        let ids: Vec<String> = references.iter().cloned().collect();
        let found: Vec<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_user_group WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(&ids)
        .fetch_all(&mut *conn)
        .await?;
        let found: BTreeSet<String> = found.into_iter().collect();
        if let Some(missing) = references.iter().find(|id| !found.contains(*id)) {
            return Err(DynamicGroupError::InvalidRule(format!(
                "user group `{missing}` does not exist"
            )));
        }
    }
    let position_references = collect_position_references(rule);
    if !position_references.is_empty() {
        let ids: Vec<String> = position_references.iter().cloned().collect();
        let found: Vec<String> = sqlx::query_scalar(
            "SELECT id_ FROM brainid_position WHERE id_ = ANY($1) AND (is_deleted IS NULL OR is_deleted = FALSE)",
        )
        .bind(&ids)
        .fetch_all(&mut *conn)
        .await?;
        let found: BTreeSet<String> = found.into_iter().collect();
        if let Some(missing) = position_references.iter().find(|id| !found.contains(*id)) {
            return Err(DynamicGroupError::InvalidRule(format!(
                "position `{missing}` does not exist"
            )));
        }
    }
    let rows = sqlx::query(
        "SELECT id_, filter_rule FROM brainid_user_group WHERE group_type = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY id_",
    )
    .bind(GROUP_TYPE_DYNAMIC)
    .fetch_all(&mut *conn)
    .await?;
    let mut graph: BTreeMap<String, BTreeSet<String>> = BTreeMap::new();
    for row in &rows {
        let id: String = row.try_get("id_")?;
        let filter_rule: Option<String> = row.try_get("filter_rule")?;
        let edges = filter_rule
            .as_deref()
            .and_then(|raw| parse_rule(raw).ok())
            .map(|rule| collect_references(&rule))
            .unwrap_or_default();
        graph.insert(id, edges);
    }
    if let Some(group_id) = group_id {
        graph.insert(group_id.to_string(), references);
    }
    if let Some(cycle_nodes) = detect_cycle(&graph) {
        return Err(DynamicGroupError::InvalidRule(format!(
            "dynamic user group dependency cycle detected involving {}",
            cycle_nodes.join(", ")
        )));
    }
    Ok(())
}

pub fn collect_references(rule: &GroupRule) -> BTreeSet<String> {
    let mut references = BTreeSet::new();
    collect_group_references(rule, &mut references);
    references
}

fn collect_group_references(rule: &GroupRule, references: &mut BTreeSet<String>) {
    collect_field_references(rule, RuleField::UserGroup, references);
}

fn collect_field_references(rule: &GroupRule, field: RuleField, references: &mut BTreeSet<String>) {
    for node in &rule.conditions {
        match node {
            RuleNode::Group(group) => collect_field_references(group, field, references),
            RuleNode::Condition(condition) => {
                if condition.field != field {
                    continue;
                }
                let Some(items) = condition.value.as_ref().and_then(|value| value.as_array())
                else {
                    continue;
                };
                for item in items {
                    let Some(id) = item.as_str().map(str::trim) else {
                        continue;
                    };
                    if !id.is_empty() {
                        references.insert(id.to_string());
                    }
                }
            }
        }
    }
}

pub fn collect_position_references(rule: &GroupRule) -> BTreeSet<String> {
    let mut references = BTreeSet::new();
    collect_field_references(rule, RuleField::Position, &mut references);
    references
}

fn detect_cycle(graph: &BTreeMap<String, BTreeSet<String>>) -> Option<Vec<String>> {
    let mut indegree: HashMap<String, usize> = HashMap::new();
    for (node, edges) in graph {
        indegree.entry(node.clone()).or_insert(0);
        for edge in edges {
            *indegree.entry(edge.clone()).or_insert(0) += 1;
        }
    }
    let mut queue: VecDeque<String> = indegree
        .iter()
        .filter(|(_, degree)| **degree == 0)
        .map(|(node, _)| node.clone())
        .collect();
    let mut processed = 0;
    while let Some(node) = queue.pop_front() {
        processed += 1;
        if let Some(edges) = graph.get(&node) {
            for edge in edges {
                if let Some(degree) = indegree.get_mut(edge) {
                    *degree -= 1;
                    if *degree == 0 {
                        queue.push_back(edge.clone());
                    }
                }
            }
        }
    }
    if processed == indegree.len() {
        return None;
    }
    let mut cycle_nodes: Vec<String> = indegree
        .into_iter()
        .filter(|(_, degree)| *degree > 0)
        .map(|(node, _)| node)
        .collect();
    cycle_nodes.sort();
    Some(cycle_nodes)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::user_group::rule::parse_rule;

    fn parse(raw: &str) -> GroupRule {
        parse_rule(raw).expect("valid rule fixture")
    }

    #[test]
    fn collects_nested_user_group_references() {
        let rule = parse(
            r#"{"match":"all","conditions":[{"field":"userGroup","operator":"in","value":["a"," b "]},{"match":"any","conditions":[{"field":"userGroup","operator":"not_in","value":["c"]},{"field":"username","operator":"eq","value":"x"}]}]}"#,
        );
        assert_eq!(
            collect_references(&rule),
            BTreeSet::from(["a".to_string(), "b".to_string(), "c".to_string()])
        );
    }

    #[test]
    fn collects_position_references_separately_from_group_references() {
        let rule = parse(
            r#"{"match":"all","conditions":[{"field":"position","operator":"in","value":["p1"," p2 "]},{"field":"userGroup","operator":"in","value":["g1"]},{"match":"any","conditions":[{"field":"position","operator":"not_in","value":["p3"]}]}]}"#,
        );
        assert_eq!(
            collect_references(&rule),
            BTreeSet::from(["g1".to_string()])
        );
        assert_eq!(
            collect_position_references(&rule),
            BTreeSet::from(["p1".to_string(), "p2".to_string(), "p3".to_string()])
        );
    }

    #[test]
    fn detects_direct_and_indirect_cycles() {
        let graph = BTreeMap::from([
            ("a".to_string(), BTreeSet::from(["b".to_string()])),
            ("b".to_string(), BTreeSet::from(["c".to_string()])),
            ("c".to_string(), BTreeSet::from(["a".to_string()])),
        ]);
        assert!(detect_cycle(&graph).is_some());
        let self_reference = BTreeMap::from([("a".to_string(), BTreeSet::from(["a".to_string()]))]);
        assert!(detect_cycle(&self_reference).is_some());
        let acyclic = BTreeMap::from([
            (
                "a".to_string(),
                BTreeSet::from(["b".to_string(), "static".to_string()]),
            ),
            ("b".to_string(), BTreeSet::new()),
        ]);
        assert!(detect_cycle(&acyclic).is_none());
    }
}
