pub const HEADER_NAME_REQUEST_ID: &str = "request-id";

tokio::task_local! {
    static TRACE_ID: String;
}

pub fn current() -> Option<String> {
    TRACE_ID.try_with(Clone::clone).ok()
}

pub async fn scope<F: std::future::Future>(trace_id: String, future: F) -> F::Output {
    TRACE_ID.scope(trace_id, future).await
}

pub fn generate() -> String {
    uuid::Uuid::new_v4().simple().to_string()
}
