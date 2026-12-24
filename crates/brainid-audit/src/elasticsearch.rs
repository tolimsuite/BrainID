use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::Duration;

use chrono::NaiveDate;
use serde_json::{Map, Value, json};
use tokio::sync::Mutex;

use crate::constant::AuditIndex;
use crate::document::AuditDocument;
use crate::error::AuditError;
use crate::search::{
    AggregationKind, AggregationPlan, AuditQuery, DateHistogramAggregation, QueryFilter,
    SortDirection, TermsAggregation,
};

pub const SEARCH_PATTERN: &str = AuditIndex::SEARCH_PATTERN;
const ELASTICSEARCH_DEFAULT_URL: &str = "http://localhost:9200";
const ENV_USERNAME: &str = "BRAINID_ELASTICSEARCH_USERNAME";
const ENV_PASSWORD: &str = "BRAINID_ELASTICSEARCH_PASSWORD";
// Legacy Spring Data Elasticsearch defaults (`spring.elasticsearch.connection-timeout`
// and `spring.elasticsearch.socket-timeout`) are 10s and 30s in every service.
const CONNECT_TIMEOUT: Duration = Duration::from_secs(10);
const REQUEST_TIMEOUT: Duration = Duration::from_secs(30);

pub fn elasticsearch_url_from_env() -> String {
    brainid_support::config::var("BRAINID_ELASTICSEARCH_URIS")
        .or_else(|_| brainid_support::config::var("BRAINID_ELASTICSEARCH_URIS"))
        .ok()
        .and_then(|urls| {
            urls.split(',')
                .map(str::trim)
                .find(|url| !url.is_empty())
                .map(str::to_string)
        })
        .unwrap_or_else(|| ELASTICSEARCH_DEFAULT_URL.to_string())
}

pub fn elasticsearch_credentials_from_lookup(
    lookup: impl Fn(&str) -> Option<String>,
) -> Option<(String, Option<String>)> {
    let username = lookup(ENV_USERNAME).filter(|value| !value.trim().is_empty())?;
    let password = lookup(ENV_PASSWORD).filter(|value| !value.is_empty());
    Some((username, password))
}

#[derive(Clone)]
pub struct ElasticsearchAuditClient {
    base_url: String,
    client: reqwest::Client,
    username: Option<String>,
    password: Option<String>,
    template_ready: Arc<AtomicBool>,
    template_lock: Arc<Mutex<()>>,
}

impl ElasticsearchAuditClient {
    pub fn from_env() -> Self {
        let base_url = elasticsearch_url_from_env();
        match elasticsearch_credentials_from_lookup(|name| brainid_support::config::var(name).ok())
        {
            Some((username, password)) => {
                Self::with_basic_auth(base_url, username, password.as_deref())
            }
            None => Self::new(base_url),
        }
    }

    pub fn new(base_url: impl Into<String>) -> Self {
        Self::build(
            base_url.into(),
            None,
            None,
            CONNECT_TIMEOUT,
            REQUEST_TIMEOUT,
        )
    }

    pub fn with_basic_auth(
        base_url: impl Into<String>,
        username: impl Into<String>,
        password: Option<&str>,
    ) -> Self {
        Self::build(
            base_url.into(),
            Some(username.into()),
            password.map(str::to_string),
            CONNECT_TIMEOUT,
            REQUEST_TIMEOUT,
        )
    }

    fn build(
        base_url: String,
        username: Option<String>,
        password: Option<String>,
        connect_timeout: Duration,
        request_timeout: Duration,
    ) -> Self {
        let base_url = base_url.trim_end_matches('/').to_string();
        let client = reqwest::Client::builder()
            .connect_timeout(connect_timeout)
            .timeout(request_timeout)
            .build()
            .expect("elasticsearch HTTP client configuration");
        Self {
            base_url,
            client,
            username,
            password,
            template_ready: Arc::new(AtomicBool::new(false)),
            template_lock: Arc::new(Mutex::new(())),
        }
    }

    pub fn base_url(&self) -> &str {
        &self.base_url
    }

    async fn send(
        &self,
        request: reqwest::RequestBuilder,
        operation: &str,
    ) -> Result<Value, AuditError> {
        let request = match &self.username {
            Some(username) => request.basic_auth(username, self.password.as_deref()),
            None => request,
        };
        let response = request.send().await.map_err(|error| {
            let reason = if error.is_timeout() {
                "request timed out".to_string()
            } else {
                error.to_string()
            };
            AuditError::Dependency(format!(
                "elasticsearch {operation} request failed: {reason}"
            ))
        })?;
        let status = response.status();
        let text = response.text().await.unwrap_or_default();
        if !status.is_success() {
            return Err(AuditError::Dependency(format!(
                "elasticsearch {operation} failed with status {status}: {}",
                text.chars().take(500).collect::<String>()
            )));
        }
        Ok(serde_json::from_str(&text).unwrap_or(Value::Null))
    }

    pub async fn ensure_template(&self) -> Result<(), AuditError> {
        if self.template_ready.load(Ordering::Acquire) {
            return Ok(());
        }
        let _guard = self.template_lock.lock().await;
        if self.template_ready.load(Ordering::Acquire) {
            return Ok(());
        }
        let url = format!(
            "{}/_index_template/{}",
            self.base_url,
            AuditIndex::TEMPLATE_NAME
        );
        let response = self
            .send(
                self.client.put(url).json(&index_template_body()),
                "index template create",
            )
            .await
            .map_err(|_| {
                AuditError::IndexTemplateCreateFailed(AuditIndex::TEMPLATE_NAME.to_string())
            })?;
        let acknowledged = response
            .get("acknowledged")
            .and_then(Value::as_bool)
            .unwrap_or(false);
        if !acknowledged {
            return Err(AuditError::IndexTemplateCreateFailed(
                AuditIndex::TEMPLATE_NAME.to_string(),
            ));
        }
        self.template_ready.store(true, Ordering::Release);
        Ok(())
    }

    pub async fn save_document(
        &self,
        document: &AuditDocument,
        date: NaiveDate,
    ) -> Result<(), AuditError> {
        self.ensure_template().await?;
        let Some(id) = document.id.as_deref().filter(|id| !id.is_empty()) else {
            return Err(AuditError::MalformedDocument("document.id"));
        };
        let index = AuditIndex::daily_index(date);
        let mut source = serde_json::to_value(document)
            .map_err(|error| AuditError::Dependency(error.to_string()))?;
        remove_null_object_fields(&mut source);
        normalize_document_dates(&mut source);
        let url = format!("{}/{index}/_doc/{id}", self.base_url);
        self.send(self.client.put(url).json(&source), "document save")
            .await
            .map(|_| ())
    }

    pub async fn search(&self, query: &AuditQuery) -> Result<AuditSearchResult, AuditError> {
        let url = format!("{}/{}/_search", self.base_url, SEARCH_PATTERN);
        let response = self
            .send(
                self.client.post(url).json(&search_request_body(query)),
                "search",
            )
            .await?;
        parse_search_response(response)
    }

    pub async fn count(&self, query: &AuditQuery) -> Result<i64, AuditError> {
        let url = format!("{}/{}/_search", self.base_url, SEARCH_PATTERN);
        let response = self
            .send(
                self.client.post(url).json(&count_request_body(query)),
                "count",
            )
            .await?;
        Ok(parse_total_hits(&response))
    }
}

pub fn normalize_document_dates(source: &mut Value) {
    let Some(object) = source.as_object_mut() else {
        return;
    };
    if let Some(timestamp) = object.get_mut("@timestamp") {
        normalize_date_value(timestamp);
    }
    if let Some(event) = object.get_mut("event").and_then(Value::as_object_mut)
        && let Some(time) = event.get_mut("time")
    {
        normalize_date_value(time);
    }
}

fn normalize_date_value(value: &mut Value) {
    let Some(text) = value.as_str() else {
        return;
    };
    let Ok(parsed) = chrono::DateTime::parse_from_rfc3339(text) else {
        return;
    };
    *value = Value::String(
        parsed
            .with_timezone(&chrono::Utc)
            .to_rfc3339_opts(chrono::SecondsFormat::Millis, true),
    );
}

pub fn remove_null_object_fields(value: &mut Value) {
    match value {
        Value::Object(map) => {
            map.retain(|_, field| !field.is_null());
            for field in map.values_mut() {
                remove_null_object_fields(field);
            }
        }
        Value::Array(items) => {
            for item in items {
                remove_null_object_fields(item);
            }
        }
        _ => {}
    }
}

pub fn index_template_body() -> Value {
    let properties = json!({
        "id": {"type": "keyword"},
        "request_id": {"type": "keyword"},
        "session_id": {"type": "keyword"},
        "actor": {"type": "object", "properties": {
            "id": {"type": "keyword"},
            "type": {"type": "keyword"},
            "auth_type": {"type": "keyword"}
        }},
        "event": {"type": "object", "properties": {
            "type": {"type": "keyword"},
            "param": {"type": "text"},
            "content": {"type": "text"},
            "result": {"type": "text"},
            "time": {"type": "date"},
            "status": {"type": "keyword"}
        }},
        "targets": {"type": "object", "properties": {
            "id": {"type": "keyword"},
            "name": {"type": "keyword"},
            "type": {"type": "keyword"}
        }},
        "user_agent": {"type": "object", "properties": {
            "device_type": {"type": "keyword"},
            "platform": {"type": "keyword"},
            "platform_version": {"type": "keyword"},
            "browser": {"type": "keyword"},
            "browser_type": {"type": "keyword"},
            "browser_major_version": {"type": "keyword"}
        }},
        "geo_location": {"type": "object", "properties": {
            "ip": {"type": "keyword"},
            "continent_code": {"type": "keyword"},
            "continent_name": {"type": "keyword"},
            "country_code": {"type": "keyword"},
            "country_name": {"type": "keyword"},
            "province_code": {"type": "keyword"},
            "province_name": {"type": "keyword"},
            "city_code": {"type": "keyword"},
            "city_name": {"type": "keyword"},
            "point": {"type": "geo_point"},
            "provider": {"type": "keyword"},
            "provider_name": {"type": "keyword"}
        }},
        "@timestamp": {"type": "date"}
    });
    json!({
        "index_patterns": [AuditIndex::SEARCH_PATTERN],
        "template": {"mappings": {"properties": properties}}
    })
}

pub fn filter_json(filter: &QueryFilter) -> Value {
    match filter {
        QueryFilter::Term { field, value } => {
            let mut term = Map::new();
            term.insert((*field).to_string(), Value::String(value.clone()));
            json!({ "term": Value::Object(term) })
        }
        QueryFilter::Terms { field, values } => {
            let mut terms = Map::new();
            terms.insert(
                (*field).to_string(),
                Value::Array(values.iter().cloned().map(Value::String).collect()),
            );
            json!({ "terms": Value::Object(terms) })
        }
        QueryFilter::DateRange { field, gte, lte } => {
            let mut range = Map::new();
            let mut bounds = Map::new();
            if let Some(gte) = gte {
                bounds.insert("gte".to_string(), Value::String(gte.clone()));
            }
            if let Some(lte) = lte {
                bounds.insert("lte".to_string(), Value::String(lte.clone()));
            }
            range.insert((*field).to_string(), Value::Object(bounds));
            json!({ "range": Value::Object(range) })
        }
    }
}

pub fn aggregation_json(plan: &AggregationPlan) -> Value {
    let mut definition = Map::new();
    match &plan.kind {
        AggregationKind::Terms(terms) => {
            definition.insert("terms".to_string(), terms_agg_json(terms));
        }
        AggregationKind::DateHistogram(histogram) => {
            definition.insert("date_histogram".to_string(), date_histogram_json(histogram));
        }
    }
    if !plan.aggregations.is_empty() {
        definition.insert("aggs".to_string(), aggregations_json(&plan.aggregations));
    }
    Value::Object(definition)
}

pub fn aggregations_json(plans: &[AggregationPlan]) -> Value {
    let mut map = Map::new();
    for plan in plans {
        map.insert(plan.name.clone(), aggregation_json(plan));
    }
    Value::Object(map)
}

fn terms_agg_json(terms: &TermsAggregation) -> Value {
    let mut map = Map::new();
    map.insert("field".to_string(), Value::String(terms.field.to_string()));
    map.insert("size".to_string(), json!(terms.size));
    if let Some((field, direction)) = &terms.order {
        let mut order = Map::new();
        order.insert(
            field.clone(),
            Value::String(sort_direction(direction).to_string()),
        );
        map.insert("order".to_string(), Value::Object(order));
    }
    Value::Object(map)
}

fn date_histogram_json(histogram: &DateHistogramAggregation) -> Value {
    let mut map = Map::new();
    map.insert(
        "field".to_string(),
        Value::String(histogram.field.to_string()),
    );
    map.insert(
        "calendar_interval".to_string(),
        Value::String(histogram.calendar_interval.code().to_string()),
    );
    map.insert(
        "time_zone".to_string(),
        Value::String(histogram.time_zone.clone()),
    );
    map.insert("min_doc_count".to_string(), json!(histogram.min_doc_count));
    if let Some((min, max)) = histogram.extended_bounds {
        map.insert(
            "extended_bounds".to_string(),
            json!({ "min": min, "max": max }),
        );
    }
    Value::Object(map)
}

fn sort_direction(direction: &SortDirection) -> &'static str {
    match direction {
        SortDirection::Asc => "asc",
        SortDirection::Desc => "desc",
    }
}

pub fn search_request_body(query: &AuditQuery) -> Value {
    let mut body = base_query_body(query);
    if let Some(sort) = &query.sort {
        let mut spec = Map::new();
        let mut order = Map::new();
        order.insert(
            "order".to_string(),
            Value::String(sort_direction(&sort.direction).to_string()),
        );
        spec.insert(sort.field.to_string(), Value::Object(order));
        body.insert("sort".to_string(), Value::Array(vec![Value::Object(spec)]));
    }
    if let Some(page) = query.page {
        body.insert("from".to_string(), json!(page.page * page.size));
        body.insert("size".to_string(), json!(page.size));
    } else if let Some(max_results) = query.max_results {
        body.insert("size".to_string(), json!(max_results));
    } else {
        body.insert("size".to_string(), json!(10));
    }
    if query.track_total_hits {
        body.insert("track_total_hits".to_string(), json!(true));
    }
    if !query.aggregations.is_empty() {
        body.insert("aggs".to_string(), aggregations_json(&query.aggregations));
    }
    Value::Object(body)
}

pub fn count_request_body(query: &AuditQuery) -> Value {
    let mut body = base_query_body(query);
    body.insert("size".to_string(), json!(0));
    body.insert("track_total_hits".to_string(), json!(true));
    Value::Object(body)
}

fn base_query_body(query: &AuditQuery) -> Map<String, Value> {
    let filters: Vec<Value> = query.filters.iter().map(filter_json).collect();
    let mut body = Map::new();
    body.insert(
        "query".to_string(),
        json!({ "bool": { "filter": filters } }),
    );
    body
}

#[derive(Debug, Clone, Default, PartialEq)]
pub struct AuditSearchResult {
    pub documents: Vec<AuditDocument>,
    pub total: i64,
    pub aggregations: Option<Value>,
}

pub fn parse_total_hits(response: &Value) -> i64 {
    let total = response.pointer("/hits/total");
    if let Some(value) = total.and_then(Value::as_i64) {
        return value;
    }
    total
        .and_then(|total| total.get("value"))
        .and_then(Value::as_i64)
        .unwrap_or(0)
}

pub fn parse_search_response(response: Value) -> Result<AuditSearchResult, AuditError> {
    let total = parse_total_hits(&response);
    let hits = response
        .pointer("/hits/hits")
        .and_then(Value::as_array)
        .cloned()
        .unwrap_or_default();
    let mut documents = Vec::with_capacity(hits.len());
    for hit in hits {
        let source = hit
            .get("_source")
            .cloned()
            .ok_or(AuditError::MalformedDocument("hits._source"))?;
        let document: AuditDocument = serde_json::from_value(source)
            .map_err(|_| AuditError::MalformedDocument("hits._source"))?;
        documents.push(document);
    }
    let aggregations = response.get("aggregations").cloned();
    Ok(AuditSearchResult {
        documents,
        total,
        aggregations,
    })
}

pub fn required_aggregation<'a>(
    aggregations: Option<&'a Value>,
    name: &str,
) -> Result<&'a Value, AuditError> {
    let aggregations = aggregations.ok_or(AuditError::MissingAggregationResults)?;
    aggregations
        .get(name)
        .ok_or_else(|| AuditError::MissingAggregation(name.to_string()))
}

pub fn term_buckets(aggregation: &Value) -> Result<Vec<(String, i64)>, AuditError> {
    let buckets = aggregation
        .get("buckets")
        .and_then(Value::as_array)
        .ok_or(AuditError::MissingAggregation("buckets".to_string()))?;
    let mut results = Vec::with_capacity(buckets.len());
    for bucket in buckets {
        let key = bucket
            .get("key")
            .map(|key| match key {
                Value::String(value) => value.clone(),
                other => other.to_string(),
            })
            .unwrap_or_default();
        let count = bucket.get("doc_count").and_then(Value::as_i64).unwrap_or(0);
        results.push((key, count));
    }
    Ok(results)
}

pub fn date_histogram_buckets(aggregation: &Value) -> Result<Vec<(i64, i64)>, AuditError> {
    let buckets = aggregation
        .get("buckets")
        .and_then(Value::as_array)
        .ok_or(AuditError::MissingAggregation("buckets".to_string()))?;
    let mut results = Vec::with_capacity(buckets.len());
    for bucket in buckets {
        let key = bucket
            .get("key")
            .and_then(|value| value.as_i64().or_else(|| value.as_f64().map(|v| v as i64)))
            .unwrap_or(0);
        let count = bucket.get("doc_count").and_then(Value::as_i64).unwrap_or(0);
        results.push((key, count));
    }
    Ok(results)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::search::AuditQueryFactory;
    use brainid_support::repository::page::PageModel;

    #[test]
    fn elasticsearch_timeouts_match_the_legacy_spring_defaults() {
        // legacy: spring.elasticsearch.connection-timeout=10s, socket-timeout=30s.
        assert_eq!(CONNECT_TIMEOUT, Duration::from_secs(10));
        assert_eq!(REQUEST_TIMEOUT, Duration::from_secs(30));
    }

    #[test]
    fn builds_list_query_json_with_filters_sort_and_paging() {
        let page = PageModel::default();
        let query = AuditQueryFactory::audit_list_query(
            Some(&["user-1".to_string()]),
            Some("user"),
            None,
            None,
            None,
            None,
            &page,
        )
        .unwrap();
        let body = search_request_body(&query);
        let filters = body
            .pointer("/query/bool/filter")
            .unwrap()
            .as_array()
            .unwrap();
        assert_eq!(filters.len(), 2);
        assert_eq!(filters[0]["terms"]["actor.id"][0], "user-1");
        assert_eq!(filters[1]["term"]["actor.type"], "user");
        assert_eq!(body["from"], 0);
        assert_eq!(body["size"], 10);
        assert_eq!(body["sort"][0]["event.time"]["order"], "desc");
        assert_eq!(body["track_total_hits"], true);
    }

    #[test]
    fn builds_status_aggregation_json() {
        let start = NaiveDate::from_ymd_opt(2026, 12, 1)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap();
        let end = NaiveDate::from_ymd_opt(2026, 12, 2)
            .unwrap()
            .and_hms_opt(0, 0, 0)
            .unwrap();
        let query = AuditQueryFactory::authn_quantity_query(
            &[crate::event::types::EventType::LoginUc],
            start,
            end,
            crate::enums::AuditTimeInterval::Hour,
        )
        .unwrap();
        let body = search_request_body(&query);
        let group = &body["aggs"]["statusGroup"];
        assert_eq!(group["terms"]["field"], "event.status");
        assert_eq!(
            group["aggs"]["count"]["date_histogram"]["calendar_interval"],
            "hour"
        );
        assert_eq!(group["aggs"]["count"]["date_histogram"]["min_doc_count"], 0);
        assert!(group["aggs"]["count"]["date_histogram"]["extended_bounds"].is_object());
    }

    #[test]
    fn parses_hits_total_and_documents() {
        let response = json!({
            "hits": {
                "total": {"value": 2, "relation": "eq"},
                "hits": [
                    {"_id": "a", "_source": {"id": "a", "request_id": "r", "event": {"type": "brainid:event:login:uc", "status": "success", "time": "2026-12-01T00:00:00Z"}}}
                ]
            },
            "aggregations": {"providers": {"buckets": [{"key": "sms", "doc_count": 3}]}}
        });
        let parsed = parse_search_response(response).unwrap();
        assert_eq!(parsed.total, 2);
        assert_eq!(parsed.documents.len(), 1);
        assert_eq!(parsed.documents[0].id.as_deref(), Some("a"));
        let buckets = term_buckets(&parsed.aggregations.unwrap()["providers"]).unwrap();
        assert_eq!(buckets, vec![("sms".to_string(), 3)]);
    }

    #[test]
    fn removes_null_fields_from_serialized_document() {
        let value = json!({"a": null, "b": {"c": null, "d": 1}, "e": [null, {"f": null}]});
        let mut value = value;
        remove_null_object_fields(&mut value);
        assert_eq!(value, json!({"b": {"d": 1}, "e": [null, {}]}));
    }

    #[test]
    fn serializes_one_sided_date_ranges_without_missing_bounds() {
        let filter = QueryFilter::DateRange {
            field: "event.time",
            gte: Some("2026-12-01T00:00:00Z".to_string()),
            lte: None,
        };
        assert_eq!(
            filter_json(&filter),
            json!({"range": {"event.time": {"gte": "2026-12-01T00:00:00Z"}}})
        );
    }

    fn empty_query() -> AuditQuery {
        AuditQuery {
            filters: Vec::new(),
            sort: None,
            page: None,
            track_total_hits: false,
            max_results: None,
            aggregations: Vec::new(),
        }
    }

    async fn read_http_request(stream: &mut tokio::net::TcpStream) -> String {
        use tokio::io::AsyncReadExt;
        let mut buffer = Vec::new();
        loop {
            let mut chunk = [0u8; 1024];
            let read = stream.read(&mut chunk).await.unwrap();
            if read == 0 {
                break;
            }
            buffer.extend_from_slice(&chunk[..read]);
            if buffer.windows(4).any(|window| window == b"\r\n\r\n") {
                break;
            }
        }
        String::from_utf8_lossy(&buffer).to_string()
    }

    #[test]
    fn reads_elasticsearch_credentials_from_configured_environment() {
        let credentials = elasticsearch_credentials_from_lookup(|name| match name {
            ENV_USERNAME => Some("elastic".to_string()),
            ENV_PASSWORD => Some("secret".to_string()),
            _ => None,
        });
        assert_eq!(
            credentials,
            Some(("elastic".to_string(), Some("secret".to_string())))
        );
        assert!(
            elasticsearch_credentials_from_lookup(
                |name| (name == ENV_PASSWORD).then(|| "secret".to_string())
            )
            .is_none()
        );
        assert!(
            elasticsearch_credentials_from_lookup(
                |name| (name == ENV_USERNAME).then(|| "  ".to_string())
            )
            .is_none()
        );
    }

    #[tokio::test]
    async fn search_sends_basic_auth_credentials() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let server = tokio::spawn(async move {
            let (mut stream, _) = listener.accept().await.unwrap();
            let request = read_http_request(&mut stream).await;
            use tokio::io::AsyncWriteExt;
            stream
                .write_all(
                    b"HTTP/1.1 200 OK\r\ncontent-type: application/json\r\ncontent-length: 2\r\nconnection: close\r\n\r\n{}",
                )
                .await
                .unwrap();
            request
        });
        let client = ElasticsearchAuditClient::with_basic_auth(
            format!("http://{address}"),
            "elastic",
            Some("secret"),
        );
        let result = client.search(&empty_query()).await.unwrap();
        assert_eq!(result.total, 0);
        let request = server.await.unwrap().to_ascii_lowercase();
        assert!(
            request.contains("authorization: basic zwxhc3rpyzpzzwnyzxq="),
            "request: {request}"
        );
    }

    #[tokio::test]
    async fn search_times_out_when_the_server_does_not_respond() {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let server = tokio::spawn(async move {
            let (_stream, _) = listener.accept().await.unwrap();
            std::future::pending::<()>().await;
        });
        let client = ElasticsearchAuditClient::build(
            format!("http://{address}"),
            None,
            None,
            Duration::from_millis(50),
            Duration::from_millis(50),
        );
        let error = client.search(&empty_query()).await.unwrap_err();
        assert!(
            matches!(
                &error,
                AuditError::Dependency(message) if message.contains("timed out")
            ),
            "unexpected error: {error:?}"
        );
        server.abort();
    }
}
