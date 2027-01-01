use std::fs;
use std::path::{Path, PathBuf};

use serde_json::Value;

fn read(path: &Path) -> Result<String, String> {
    fs::read_to_string(path).map_err(|error| format!("{}: {error}", path.display()))
}

fn document_version(version: &str) -> Result<String, String> {
    let Some((numeric, year)) = version.trim().split_once("+R") else {
        return Err(format!(
            "VERSIONS must use MAJOR.MINOR.BUILD.PATCH+RYYYY: {version}"
        ));
    };
    let parts = numeric.split('.').collect::<Vec<_>>();
    let valid_part = |part: &str| !part.is_empty() && part.chars().all(|c| c.is_ascii_digit());
    if parts.len() != 4
        || parts.iter().any(|part| !valid_part(part))
        || year.len() != 4
        || !valid_part(year)
    {
        return Err(format!(
            "VERSIONS must use MAJOR.MINOR.BUILD.PATCH+RYYYY: {version}"
        ));
    }
    Ok(format!("{numeric}-R{year}"))
}

fn load_contract(root: &Path) -> Result<Value, String> {
    let version = read(&root.join("VERSIONS"))?;
    let path = root.join(format!(
        "api-docs/openapi/v3_0/apis_api_{}.json",
        document_version(&version)?
    ));
    let text = read(&path)?;
    serde_json::from_str(&text).map_err(|error| format!("{}: {error}", path.display()))
}

fn api_base_path(document: &Value) -> Result<String, String> {
    let paths = document["paths"]
        .as_object()
        .ok_or_else(|| "OpenAPI contract has no paths object".to_string())?;
    let first = paths
        .keys()
        .next()
        .ok_or_else(|| "OpenAPI contract has no paths".to_string())?;
    let common = paths.keys().fold(first.clone(), |prefix, path| {
        prefix
            .chars()
            .zip(path.chars())
            .take_while(|(left, right)| left == right)
            .map(|(left, _)| left)
            .collect()
    });
    let base = common
        .rfind('/')
        .map(|index| &common[..index])
        .filter(|value| value.starts_with('/'))
        .ok_or_else(|| format!("cannot derive API base path from {common}"))?;
    Ok(base.to_string())
}

fn run() -> Result<(), String> {
    let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../..");
    let document = load_contract(&root)?;
    let base = api_base_path(&document)?;
    let entry = read(&root.join("web/packages/api-client/entry/api-client.ts"))?;
    let expected = format!("export const apiBasePath = \"{base}\";");
    if !entry.contains(&expected) {
        return Err(format!("entry/api-client.ts is missing {expected}"));
    }
    let mut api_source = read(&root.join("web/packages/api-client/src/api.ts"))?;
    let api_dir = root.join("web/packages/api-client/src/api");
    let mut files = fs::read_dir(&api_dir)
        .map_err(|error| format!("{}: {error}", api_dir.display()))?
        .filter_map(Result::ok)
        .map(|entry| entry.path())
        .filter(|path| path.extension().and_then(|value| value.to_str()) == Some("ts"))
        .collect::<Vec<_>>();
    files.sort();
    for path in files {
        api_source.push_str(&read(&path)?);
    }
    let mut missing = Vec::new();
    let mut total = 0usize;
    for path_item in document["paths"]
        .as_object()
        .ok_or_else(|| "OpenAPI contract has no paths object".to_string())?
        .values()
    {
        for method in ["get", "post", "put", "delete", "patch", "head", "options"] {
            let Some(operation) = path_item.get(method) else {
                continue;
            };
            let Some(id) = operation["operationId"].as_str() else {
                return Err(format!("{method} operation is missing operationId"));
            };
            total += 1;
            if !api_source.contains(&format!("{id}: async (")) {
                missing.push(id.to_string());
            }
        }
    }
    if !missing.is_empty() {
        missing.sort();
        return Err(format!(
            "API client is missing {} OpenAPI operations: {}",
            missing.len(),
            missing.join(", ")
        ));
    }
    println!("OpenAPI client check passed: {total} operations, base path {base}");
    Ok(())
}

fn main() {
    if let Err(error) = run() {
        eprintln!("{error}");
        std::process::exit(1);
    }
}

#[cfg(test)]
mod tests {
    use super::document_version;

    #[test]
    fn projects_hybrid_version_to_openapi_document_name() {
        assert_eq!(document_version("1.0.1.1+R2027").unwrap(), "1.0.1.1-R2027");
    }

    #[test]
    fn rejects_non_hybrid_versions() {
        assert!(document_version("0.1.14-ga").is_err());
        assert!(document_version("1.0.1.1+2027").is_err());
    }
}
