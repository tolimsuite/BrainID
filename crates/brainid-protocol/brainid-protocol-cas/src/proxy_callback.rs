use async_trait::async_trait;
use brainid_protocol_core::http::append_query_parameter;

#[async_trait]
pub trait CasProxyCallback: Send + Sync {
    async fn validate(&self, pgt_url: &str, pgt_id: &str, pgt_iou: &str) -> bool;
}

#[async_trait]
impl<F> CasProxyCallback for F
where
    F: Fn(&str, &str, &str) -> bool + Send + Sync,
{
    async fn validate(&self, pgt_url: &str, pgt_id: &str, pgt_iou: &str) -> bool {
        self(pgt_url, pgt_id, pgt_iou)
    }
}

pub fn build_proxy_callback_url(pgt_url: &str, pgt_id: &str, pgt_iou: &str) -> String {
    let url = append_query_parameter(pgt_url, "pgtId", pgt_id);
    append_query_parameter(&url, "pgtIou", pgt_iou)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_callback_url_with_encoded_query_parameters() {
        assert_eq!(
            build_proxy_callback_url("https://app.example.com/pgt", "PGT-1", "PGTIOU-1"),
            "https://app.example.com/pgt?pgtId=PGT-1&pgtIou=PGTIOU-1"
        );
        assert_eq!(
            build_proxy_callback_url(
                "https://app.example.com/pgt?state=a%20b",
                "PGT-1",
                "PGTIOU+1"
            ),
            "https://app.example.com/pgt?state=a%20b&pgtId=PGT-1&pgtIou=PGTIOU%2B1"
        );
    }
}
