use pinyin::ToPinyin;

pub fn get_first_spell_pinyin(source: &str, full_spell: bool) -> String {
    let mut result = String::new();
    for (index, character) in source.chars().enumerate() {
        if let Some(pinyin) = character.to_pinyin() {
            let plain = pinyin.plain();
            if full_spell || index == 0 {
                result.push_str(plain);
            } else if let Some(first) = plain.chars().next() {
                result.push(first);
            }
        } else if character.is_ascii_alphabetic() {
            result.push(character);
        }
    }
    result.to_lowercase()
}

pub fn get_pin_yin_head_char(source: &str) -> String {
    let mut result = String::new();
    for character in source.chars() {
        if let Some(pinyin) = character.to_pinyin() {
            if let Some(first) = pinyin.plain().chars().next() {
                result.push(first);
            }
        } else {
            result.push(character);
        }
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_chinese_names_to_pinyin() {
        assert_eq!(get_first_spell_pinyin("张三", true), "zhangsan");
        assert_eq!(get_first_spell_pinyin("张三", false), "zhangs");
        assert_eq!(get_pin_yin_head_char("张三"), "zs");
        assert_eq!(get_first_spell_pinyin("Alice", true), "alice");
        assert_eq!(get_first_spell_pinyin("张!", true), "zhang");
        assert_eq!(get_pin_yin_head_char("张!"), "z!");
    }
}
