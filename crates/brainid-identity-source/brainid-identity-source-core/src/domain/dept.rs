use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Default, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Dept {
    pub dept_id: String,
    pub parent_id: Option<String>,
    pub name: Option<String>,
    pub order: Option<i64>,
    pub children: Vec<Dept>,
}

impl Dept {
    pub fn is_leaf(&self) -> bool {
        self.children.is_empty()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn leaf_department_has_no_children() {
        let mut dept = Dept {
            dept_id: "root".to_string(),
            ..Default::default()
        };
        assert!(dept.is_leaf());
        dept.children.push(Dept {
            dept_id: "child".to_string(),
            ..Default::default()
        });
        assert!(!dept.is_leaf());
    }

    #[test]
    fn serializes_camel_case_field_names() {
        let dept = Dept {
            dept_id: "1".to_string(),
            parent_id: Some("0".to_string()),
            name: Some("Engineering".to_string()),
            order: Some(3),
            children: Vec::new(),
        };
        let json = serde_json::to_value(&dept).unwrap();
        assert_eq!(json["deptId"], "1");
        assert_eq!(json["parentId"], "0");
        assert_eq!(json["name"], "Engineering");
        assert_eq!(json["order"], 3);
        let decoded: Dept = serde_json::from_value(json).unwrap();
        assert_eq!(decoded, dept);
    }
}
