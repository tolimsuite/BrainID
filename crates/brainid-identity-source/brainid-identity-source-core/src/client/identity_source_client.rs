use async_trait::async_trait;
use brainid_support::exception::BrainIdException;

use crate::domain::{Dept, User};

#[async_trait]
pub trait IdentitySourceClient: Send + Sync {
    async fn get_user_list_for_dept(&self, dept: &Dept) -> Result<Vec<User>, BrainIdException> {
        let mut users = Vec::new();
        let mut pending = vec![dept];
        while let Some(current) = pending.pop() {
            users.extend(self.get_user_list_by_dept_id(&current.dept_id).await?);
            pending.extend(current.children.iter().rev());
        }
        Ok(users)
    }

    async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException>;

    async fn get_dept_list_by_id(&self, id: &str) -> Result<Vec<Dept>, BrainIdException>;

    async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException>;

    async fn get_user(&self, id: &str) -> Result<User, BrainIdException>;

    async fn get_user_list_by_dept_id(&self, dept_id: &str) -> Result<Vec<User>, BrainIdException>;

    async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException>;
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;

    struct TreeClient {
        users: HashMap<String, Vec<User>>,
        failing: Option<String>,
    }

    #[async_trait]
    impl IdentitySourceClient for TreeClient {
        async fn get_dept(&self, id: &str) -> Result<Dept, BrainIdException> {
            Ok(Dept {
                dept_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_dept_list_by_id(&self, _id: &str) -> Result<Vec<Dept>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_dept_list(&self) -> Result<Vec<Dept>, BrainIdException> {
            Ok(Vec::new())
        }

        async fn get_user(&self, id: &str) -> Result<User, BrainIdException> {
            Ok(User {
                user_id: id.to_string(),
                ..Default::default()
            })
        }

        async fn get_user_list_by_dept_id(
            &self,
            dept_id: &str,
        ) -> Result<Vec<User>, BrainIdException> {
            if self.failing.as_deref() == Some(dept_id) {
                return Err(BrainIdException::new(format!("failed: {dept_id}")));
            }
            Ok(self.users.get(dept_id).cloned().unwrap_or_default())
        }

        async fn get_user_list(&self) -> Result<Vec<User>, BrainIdException> {
            Ok(Vec::new())
        }
    }

    fn user(id: &str) -> User {
        User {
            user_id: id.to_string(),
            ..Default::default()
        }
    }

    #[tokio::test]
    async fn default_user_list_walks_department_tree_depth_first() {
        let tree = Dept {
            dept_id: "root".to_string(),
            children: vec![
                Dept {
                    dept_id: "a".to_string(),
                    children: vec![Dept {
                        dept_id: "c".to_string(),
                        ..Default::default()
                    }],
                    ..Default::default()
                },
                Dept {
                    dept_id: "b".to_string(),
                    ..Default::default()
                },
            ],
            ..Default::default()
        };
        let mut users = HashMap::new();
        users.insert("root".to_string(), vec![user("r")]);
        users.insert("a".to_string(), vec![user("a")]);
        users.insert("c".to_string(), vec![user("c")]);
        users.insert("b".to_string(), vec![user("b")]);
        let client = TreeClient {
            users,
            failing: None,
        };
        let list = client.get_user_list_for_dept(&tree).await.unwrap();
        let ids: Vec<&str> = list.iter().map(|user| user.user_id.as_str()).collect();
        assert_eq!(ids, vec!["r", "a", "c", "b"]);
    }

    #[tokio::test]
    async fn default_user_list_propagates_child_failure() {
        let tree = Dept {
            dept_id: "root".to_string(),
            children: vec![Dept {
                dept_id: "broken".to_string(),
                ..Default::default()
            }],
            ..Default::default()
        };
        let client = TreeClient {
            users: HashMap::new(),
            failing: Some("broken".to_string()),
        };
        let error = client.get_user_list_for_dept(&tree).await.unwrap_err();
        assert_eq!(error.description(), "failed: broken");
    }
}
