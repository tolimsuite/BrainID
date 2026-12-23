use std::path::{Component, Path, PathBuf};

fn existing_resource(location: &Path, resource_path: &str) -> Option<PathBuf> {
    let relative = Path::new(resource_path);
    if relative.is_absolute()
        || relative.components().any(|component| {
            matches!(
                component,
                Component::ParentDir | Component::RootDir | Component::Prefix(_)
            )
        })
    {
        return None;
    }
    let base = std::fs::canonicalize(location).ok()?;
    let candidate = base.join(relative);
    let canonical = std::fs::canonicalize(candidate).ok()?;
    if !canonical.starts_with(&base) || !canonical.is_file() {
        return None;
    }
    Some(canonical)
}

fn has_extension(resource_path: &str) -> bool {
    let file_name = resource_path.rsplit('/').next().unwrap_or(resource_path);
    match file_name.rsplit_once('.') {
        Some((_, extension)) => !extension.is_empty(),
        None => false,
    }
}

pub fn resolve_frontend_resource(location: &Path, resource_path: &str) -> Option<PathBuf> {
    if let Some(existing) = existing_resource(location, resource_path) {
        return Some(existing);
    }
    if has_extension(resource_path) {
        return None;
    }
    existing_resource(location, "index.html")
}

#[cfg(test)]
mod tests {
    use std::fs;

    use super::*;

    fn location() -> tempfile::TempDir {
        let directory = tempfile::tempdir().unwrap();
        fs::write(directory.path().join("index.html"), "<html></html>").unwrap();
        directory
    }

    #[test]
    fn serves_existing_resource() {
        let directory = location();
        fs::write(
            directory.path().join("umi.12345678.js"),
            "console.log('ok');",
        )
        .unwrap();
        let resource = resolve_frontend_resource(directory.path(), "umi.12345678.js").unwrap();
        assert_eq!(resource.file_name().unwrap(), "umi.12345678.js");
    }

    #[test]
    fn falls_back_to_index_for_extensionless_spa_route() {
        let directory = location();
        let resource = resolve_frontend_resource(directory.path(), "account/profile").unwrap();
        assert_eq!(resource.file_name().unwrap(), "index.html");
    }

    #[test]
    fn does_not_fall_back_to_index_for_missing_hashed_asset() {
        let directory = location();
        assert_eq!(
            resolve_frontend_resource(directory.path(), "missing.12345678.js"),
            None
        );
    }

    #[test]
    fn does_not_fall_back_to_index_for_missing_file_with_extension() {
        let directory = location();
        assert_eq!(
            resolve_frontend_resource(directory.path(), "favicon.ico"),
            None
        );
    }

    #[test]
    fn rejects_paths_that_escape_the_frontend_location() {
        let directory = location();
        assert_eq!(
            resolve_frontend_resource(directory.path(), "../outside.html"),
            None
        );
        assert_eq!(
            resolve_frontend_resource(directory.path(), "/etc/passwd.html"),
            None
        );
        let fallback = resolve_frontend_resource(directory.path(), "../outside").unwrap();
        assert_eq!(fallback.file_name().unwrap(), "index.html");
    }
}
