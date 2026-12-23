const HANDLER_SUFFIXES: &[&str] = &["controller", "endpoint", "entrypoint"];

fn is_kebab_case(value: &str) -> bool {
    if value.is_empty() {
        return false;
    }
    let segments: Vec<&str> = value.split('-').collect();
    if segments.len() < 2 {
        return false;
    }
    segments.iter().all(|segment| {
        !segment.is_empty()
            && segment
                .bytes()
                .all(|byte| byte.is_ascii_lowercase() || byte.is_ascii_digit())
    })
}

pub fn display_name(tag_name: &str) -> String {
    if !is_kebab_case(tag_name) {
        return tag_name.to_string();
    }
    let mut words: Vec<&str> = tag_name.split('-').collect();
    if words.len() > 1
        && words
            .last()
            .is_some_and(|suffix| HANDLER_SUFFIXES.contains(suffix))
    {
        words.pop();
    }
    let mut display = String::new();
    for (index, word) in words.iter().enumerate() {
        if index > 0 {
            display.push(' ');
        }
        let word = word.to_ascii_lowercase();
        if index == 0 {
            let mut characters = word.chars();
            if let Some(first) = characters.next() {
                display.push(first.to_ascii_uppercase());
                display.extend(characters);
            }
        } else {
            display.push_str(&word);
        }
    }
    display
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_generated_handler_tags_to_sentence_case() {
        assert_eq!(display_name("account-controller"), "Account");
        assert_eq!(
            display_name("current-session-status-endpoint"),
            "Current session status"
        );
        assert_eq!(display_name("current-user-endpoint"), "Current user");
        assert_eq!(
            display_name("identity-source-event-receive-endpoint"),
            "Identity source event receive"
        );
        assert_eq!(display_name("public-secret-endpoint"), "Public secret");
        assert_eq!(display_name("user-profile-controller"), "User profile");
    }

    #[test]
    fn keeps_explicit_tags_untouched() {
        assert_eq!(display_name("App management"), "App management");
        assert_eq!(display_name("System audit"), "System audit");
    }

    #[test]
    fn keeps_non_kebab_tags_untouched() {
        assert_eq!(display_name("single"), "single");
        assert_eq!(display_name("a--b"), "a--b");
        assert_eq!(display_name("-a-b"), "-a-b");
        assert_eq!(display_name(""), "");
    }
}
