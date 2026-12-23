use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BaseNode {
    pub id: String,
    pub parent_id: Option<String>,
    pub leaf: bool,
    #[serde(default)]
    pub children: Option<Vec<BaseNode>>,
}

impl BaseNode {
    pub fn new(id: impl Into<String>, parent_id: Option<String>) -> Self {
        Self {
            id: id.into(),
            parent_id,
            leaf: false,
            children: None,
        }
    }
}

pub fn get_node_list(mut nodes: Vec<BaseNode>) -> Vec<BaseNode> {
    let length = nodes.len();
    for index in 0..length {
        let id = nodes[index].id.clone();
        let mut children = Vec::new();
        for node in nodes.iter_mut() {
            if node.id != id && node.parent_id.as_deref() == Some(id.as_str()) {
                node.leaf = true;
                children.push(node.clone());
            }
        }
        if !children.is_empty() {
            nodes[index].children = Some(children);
        }
    }
    nodes.retain(|node| !node.leaf);
    nodes
}

#[cfg(test)]
mod tests {
    use super::*;

    fn node(id: &str, parent_id: Option<&str>) -> BaseNode {
        BaseNode::new(id, parent_id.map(str::to_string))
    }

    #[test]
    fn builds_a_parent_child_tree() {
        let nodes = vec![
            node("root", None),
            node("child-1", Some("root")),
            node("child-2", Some("root")),
        ];
        let roots = get_node_list(nodes);
        assert_eq!(roots.len(), 1);
        assert_eq!(roots[0].id, "root");
        let children = roots[0].children.as_ref().unwrap();
        assert_eq!(children.len(), 2);
        assert!(children.iter().all(|child| child.leaf));
        assert_eq!(children[0].id, "child-1");
    }

    #[test]
    fn keeps_nodes_without_children_as_roots() {
        let nodes = vec![node("a", None), node("b", None)];
        let roots = get_node_list(nodes);
        assert_eq!(roots.len(), 2);
        assert!(roots.iter().all(|node| node.children.is_none()));
    }
}
