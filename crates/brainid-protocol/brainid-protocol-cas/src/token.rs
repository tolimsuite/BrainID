use rand::RngExt;
use rand::distr::Alphanumeric;

const TOKEN_LENGTH: usize = 48;

pub(crate) fn prefixed_random_token(prefix: &str) -> String {
    let suffix: String = rand::rng()
        .sample_iter(Alphanumeric)
        .take(TOKEN_LENGTH)
        .map(char::from)
        .collect();
    format!("{prefix}{suffix}")
}
