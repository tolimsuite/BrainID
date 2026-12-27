pub const TOKEN_MAP_KICK_OUT: &str = "-5";

pub const TOKEN_MAP_BE_REPLACED: &str = "-4";

pub fn is_kick_out_marker(value: &str) -> bool {
    value == TOKEN_MAP_KICK_OUT
}

pub fn is_replaced_marker(value: &str) -> bool {
    value == TOKEN_MAP_BE_REPLACED
}
