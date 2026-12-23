//! Port of legacy Framework's `CronExpression` (six-field cron with the Quartz
//! day-of-month / day-of-week extensions `L`, `W` and `#`), used for identity
//! source job schedules. legacy accepts arbitrary legacy cron expressions in
//! `CronExpression.parse`; the `cron` crate only understands plain fields, so
//! the scheduling semantics live here.

use chrono::{Datelike, Duration, Months, NaiveDate, NaiveDateTime, NaiveTime, Timelike};

const MAX_ATTEMPTS: usize = 366;

const MONTHS: [&str; 12] = [
    "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
];
const DAYS: [&str; 7] = ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"];

const MACROS: [(&str, &str); 7] = [
    ("@yearly", "0 0 0 1 1 *"),
    ("@annually", "0 0 0 1 1 *"),
    ("@monthly", "0 0 0 1 * *"),
    ("@weekly", "0 0 0 * * 0"),
    ("@daily", "0 0 0 * * *"),
    ("@midnight", "0 0 0 * * *"),
    ("@hourly", "0 0 * * * *"),
];

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum FieldType {
    Second,
    Minute,
    Hour,
    DayOfMonth,
    Month,
    DayOfWeek,
}

impl FieldType {
    fn min(self) -> u32 {
        match self {
            FieldType::Second | FieldType::Minute | FieldType::Hour => 0,
            FieldType::DayOfMonth | FieldType::Month | FieldType::DayOfWeek => 1,
        }
    }

    fn max(self) -> u32 {
        match self {
            FieldType::Second | FieldType::Minute => 59,
            FieldType::Hour => 23,
            FieldType::DayOfMonth => 31,
            FieldType::Month => 12,
            FieldType::DayOfWeek => 7,
        }
    }

    fn check_valid(self, value: i64) -> Result<u32, String> {
        let valid = match self {
            FieldType::DayOfWeek => (0..=7).contains(&value),
            _ => value >= self.min() as i64 && value <= self.max() as i64,
        };
        if valid {
            Ok(value as u32)
        } else {
            Err(format!("invalid value {value} for {:?}", self))
        }
    }

    fn get(self, t: NaiveDateTime) -> u32 {
        match self {
            FieldType::Second => t.second(),
            FieldType::Minute => t.minute(),
            FieldType::Hour => t.hour(),
            FieldType::DayOfMonth => t.day(),
            FieldType::Month => t.month(),
            FieldType::DayOfWeek => t.weekday().num_days_from_monday() + 1,
        }
    }

    /// legacy's `Type.rollForward`: move to the next higher order and reset this
    /// field to its minimum, keeping lower order fields untouched.
    fn roll_forward(self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        match self {
            FieldType::Second => {
                let next = t.checked_add_signed(Duration::minutes(1))?;
                next.with_second(0)?.with_nanosecond(0)
            }
            FieldType::Minute => {
                let next = t.checked_add_signed(Duration::hours(1))?;
                next.with_minute(0)?.with_second(0)?.with_nanosecond(0)
            }
            FieldType::Hour => {
                let next = t.checked_add_signed(Duration::days(1))?;
                Some(NaiveDateTime::new(next.date(), NaiveTime::MIN))
            }
            FieldType::DayOfMonth => {
                let next = t.checked_add_months(Months::new(1))?;
                let date = NaiveDate::from_ymd_opt(next.year(), next.month(), 1)?;
                Some(NaiveDateTime::new(date, next.time()))
            }
            FieldType::Month => {
                let next = t.checked_add_months(Months::new(12))?;
                let day = next.day().min(days_in_month(next.year(), 1)?);
                let date = NaiveDate::from_ymd_opt(next.year(), 1, day)?;
                Some(NaiveDateTime::new(date, next.time()))
            }
            FieldType::DayOfWeek => {
                let next = t.checked_add_signed(Duration::days(7))?;
                let monday = next.date().checked_sub_days(chrono::Days::new(
                    next.weekday().num_days_from_monday() as u64,
                ))?;
                Some(NaiveDateTime::new(monday, next.time()))
            }
        }
    }

    /// legacy's `Type.reset`: reset this field's lower order fields to their minimum.
    fn reset_lower(self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        match self {
            FieldType::Second => t.with_nanosecond(0),
            FieldType::Minute => t.with_second(0)?.with_nanosecond(0),
            FieldType::Hour => t.with_minute(0)?.with_second(0)?.with_nanosecond(0),
            FieldType::DayOfMonth | FieldType::DayOfWeek => {
                Some(NaiveDateTime::new(t.date(), NaiveTime::MIN))
            }
            FieldType::Month => {
                let date = NaiveDate::from_ymd_opt(t.year(), t.month(), 1)?;
                Some(NaiveDateTime::new(date, NaiveTime::MIN))
            }
        }
    }
}

fn days_in_month(year: i32, month: u32) -> Option<u32> {
    let first = NaiveDate::from_ymd_opt(year, month, 1)?;
    let next = first.checked_add_months(Months::new(1))?;
    Some((next - first).num_days() as u32)
}

fn days_in_month_of(t: NaiveDateTime) -> u32 {
    days_in_month(t.year(), t.month()).unwrap_or(31)
}

fn with_field(t: NaiveDateTime, ty: FieldType, goal: u32) -> Option<NaiveDateTime> {
    match ty {
        FieldType::Second => t.with_second(goal),
        FieldType::Minute => t.with_minute(goal),
        FieldType::Hour => t.with_hour(goal),
        FieldType::DayOfMonth => t.with_day(goal),
        FieldType::Month => {
            let day = t.day().min(days_in_month(t.year(), goal)?);
            let date = NaiveDate::from_ymd_opt(t.year(), goal, day)?;
            Some(NaiveDateTime::new(date, t.time()))
        }
        FieldType::DayOfWeek => {
            let current = t.weekday().num_days_from_monday() as i64 + 1;
            let delta = goal as i64 - current;
            if delta >= 0 {
                t.checked_add_signed(Duration::days(delta))
            } else {
                t.checked_sub_signed(Duration::days(-delta))
            }
        }
    }
}

fn add_base_unit(t: NaiveDateTime, ty: FieldType, amount: u32) -> Option<NaiveDateTime> {
    match ty {
        FieldType::Second => t.checked_add_signed(Duration::seconds(amount as i64)),
        FieldType::Minute => t.checked_add_signed(Duration::minutes(amount as i64)),
        FieldType::Hour => t.checked_add_signed(Duration::hours(amount as i64)),
        FieldType::DayOfMonth | FieldType::DayOfWeek => {
            t.checked_add_signed(Duration::days(amount as i64))
        }
        FieldType::Month => t.checked_add_months(Months::new(amount)),
    }
}

/// legacy's `CronField.Type.elapseUntil`.
fn elapse_until(t: NaiveDateTime, ty: FieldType, goal: u32) -> Option<NaiveDateTime> {
    let current = ty.get(t);
    let max = if ty == FieldType::DayOfMonth {
        days_in_month_of(t)
    } else {
        ty.max()
    };
    if current < goal {
        if goal <= max {
            with_field(t, ty, goal)
        } else {
            add_base_unit(t, ty, max - current + 1)
        }
    } else {
        add_base_unit(t, ty, goal + max - current + 1 - ty.min())
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
struct BitsField {
    field_type: FieldType,
    bits: u64,
}

impl BitsField {
    fn parse(value: &str, field_type: FieldType) -> Result<Self, String> {
        if value.is_empty() {
            return Err("value must not be empty".to_string());
        }
        let mut bits = 0u64;
        for field in value.split(',') {
            let (range, delta) = match field.split_once('/') {
                Some((range_str, delta_str)) => {
                    let range = parse_range(range_str, field_type)?;
                    let range = if range_str.contains('-') {
                        range
                    } else {
                        (range.0, field_type.max())
                    };
                    let delta: i64 = parse_int(delta_str)?;
                    if delta <= 0 {
                        return Err("Incrementer delta must be 1 or higher".to_string());
                    }
                    (range, delta)
                }
                None => (parse_range(field, field_type)?, 1),
            };
            let mut i = range.0 as i64;
            while i <= range.1 as i64 {
                bits |= 1u64 << i;
                i += delta;
            }
        }
        Ok(Self { field_type, bits })
    }

    fn parse_date(value: &str, field_type: FieldType) -> Result<Self, String> {
        let value = if value == "?" { "*" } else { value };
        Self::parse(value, field_type)
    }

    fn parse_days_of_week(value: &str) -> Result<Self, String> {
        let mut field = Self::parse_date(value, FieldType::DayOfWeek)?;
        if field.bits & 1 != 0 {
            field.bits &= !1;
            field.bits |= 1u64 << 7;
        }
        Ok(field)
    }

    fn next_set_bit(&self, from: u32) -> Option<u32> {
        if from >= 64 {
            return None;
        }
        let masked = self.bits & (u64::MAX << from);
        if masked == 0 {
            None
        } else {
            Some(masked.trailing_zeros())
        }
    }

    fn next_or_same(&self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        let ty = self.field_type;
        let mut temporal = t;
        let current = ty.get(temporal);
        let mut next = self.next_set_bit(current);
        if next.is_none() {
            temporal = ty.roll_forward(temporal)?;
            next = self.next_set_bit(ty.get(temporal));
            if next.is_none() {
                temporal = ty.roll_forward(temporal)?;
                next = self.next_set_bit(0);
            }
        }
        let mut next = next?;
        if next == current {
            return Some(temporal);
        }
        let mut count = 0usize;
        let mut current = ty.get(temporal);
        while current != next && count < MAX_ATTEMPTS {
            count += 1;
            temporal = elapse_until(temporal, ty, next)?;
            current = ty.get(temporal);
            match self.next_set_bit(current) {
                Some(bit) => next = bit,
                None => {
                    temporal = ty.roll_forward(temporal)?;
                    match self.next_set_bit(ty.get(temporal)) {
                        Some(bit) => next = bit,
                        None => {
                            temporal = ty.roll_forward(temporal)?;
                            next = self.next_set_bit(0)?;
                        }
                    }
                    current = ty.get(temporal);
                }
            }
        }
        if count >= MAX_ATTEMPTS {
            return None;
        }
        ty.reset_lower(temporal)
    }
}

fn parse_int(value: &str) -> Result<i64, String> {
    value
        .parse::<i64>()
        .map_err(|_| format!("invalid number '{value}'"))
}

fn parse_range(value: &str, field_type: FieldType) -> Result<(u32, u32), String> {
    if value == "*" {
        return Ok((field_type.min(), field_type.max()));
    }
    if let Some((min_str, max_str)) = value.split_once('-') {
        let mut min = field_type.check_valid(parse_int(min_str)?)?;
        let max = field_type.check_valid(parse_int(max_str)?)?;
        if field_type == FieldType::DayOfWeek && min == 7 && max != 7 {
            min = 0;
        }
        if min > max {
            return Err(format!("invalid range '{value}'"));
        }
        Ok((min, max))
    } else {
        let single = field_type.check_valid(parse_int(value)?)?;
        Ok((single, single))
    }
}

fn replace_ordinals(value: &str, names: &[&str]) -> String {
    let mut result = value.to_uppercase();
    for (index, name) in names.iter().enumerate() {
        result = result.replace(name, &(index + 1).to_string());
    }
    result
}

#[derive(Clone, Debug, PartialEq, Eq)]
enum DomQuartz {
    LastDay,
    LastDayOffset(i64),
    LastWeekday,
    NearestWeekday(u32),
}

#[derive(Clone, Debug, PartialEq, Eq)]
enum DowQuartz {
    Last(u32),
    Nth(u32, u32),
}

#[derive(Clone, Debug, PartialEq, Eq)]
enum DateComponent {
    Bits(BitsField),
    Dom(DomQuartz),
    Dow(DowQuartz),
}

#[derive(Clone, Debug, PartialEq, Eq)]
enum DateField {
    Single(DateComponent),
    Composite(Vec<DateComponent>),
}

impl DateField {
    fn components(&self) -> &[DateComponent] {
        match self {
            DateField::Single(component) => std::slice::from_ref(component),
            DateField::Composite(components) => components,
        }
    }

    fn next_or_same(&self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        self.components()
            .iter()
            .filter_map(|component| component.next_or_same(t))
            .min()
    }
}

impl DateComponent {
    fn next_or_same(&self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        match self {
            DateComponent::Bits(field) => field.next_or_same(t),
            DateComponent::Dom(quartz) => dom_next_or_same(quartz, t),
            DateComponent::Dow(quartz) => dow_next_or_same(quartz, t),
        }
    }
}

fn is_quartz_days_of_month(value: &str) -> bool {
    value.contains('L') || value.contains('W')
}

fn is_quartz_days_of_week(value: &str) -> bool {
    value.contains('L') || value.contains('#')
}

fn parse_dom_quartz(value: &str) -> Result<DomQuartz, String> {
    if let Some(index) = value.rfind('L') {
        if index != 0 {
            return Err(format!("Unrecognized characters before 'L' in '{value}'"));
        }
        if value.len() == 2 && value.as_bytes()[1] == b'W' {
            return Ok(DomQuartz::LastWeekday);
        }
        if value.len() == 1 {
            return Ok(DomQuartz::LastDay);
        }
        let offset = parse_int(&value[1..])?;
        if offset >= 0 {
            return Err(format!("Offset '{offset}' should be < 0 '{value}'"));
        }
        return Ok(DomQuartz::LastDayOffset(offset));
    }
    if let Some(index) = value.rfind('W') {
        if index == 0 {
            return Err(format!("No day-of-month before 'W' in '{value}'"));
        }
        if index != value.len() - 1 {
            return Err(format!("Unrecognized characters after 'W' in '{value}'"));
        }
        let day = FieldType::DayOfMonth.check_valid(parse_int(&value[..index])?)?;
        return Ok(DomQuartz::NearestWeekday(day));
    }
    Err(format!("No 'L' or 'W' found in '{value}'"))
}

fn parse_day_of_week(value: &str) -> Result<u32, String> {
    let mut day = parse_int(value)?;
    if day == 0 {
        day = 7;
    }
    if !(1..=7).contains(&day) {
        return Err(format!("Invalid value for DayOfWeek: {day}"));
    }
    Ok(day as u32)
}

fn parse_dow_quartz(value: &str) -> Result<DowQuartz, String> {
    if let Some(index) = value.rfind('L') {
        if index != value.len() - 1 {
            return Err(format!("Unrecognized characters after 'L' in '{value}'"));
        }
        if index == 0 {
            return Err(format!("No day-of-week before 'L' in '{value}'"));
        }
        let day = parse_day_of_week(&value[..index])?;
        return Ok(DowQuartz::Last(day));
    }
    if let Some(index) = value.rfind('#') {
        if index == 0 {
            return Err(format!("No day-of-week before '#' in '{value}'"));
        }
        if index == value.len() - 1 {
            return Err(format!("No ordinal after '#' in '{value}'"));
        }
        let day = parse_day_of_week(&value[..index])?;
        let ordinal = parse_int(&value[index + 1..])?;
        if ordinal <= 0 {
            return Err(format!(
                "Ordinal '{ordinal}' in '{value}' must be positive number"
            ));
        }
        return Ok(DowQuartz::Nth(day, ordinal as u32));
    }
    Err(format!("No 'L' or '#' found in '{value}'"))
}

fn parse_date_field(value: &str, day_of_week: bool) -> Result<DateField, String> {
    let parts: Vec<&str> = value.split(',').collect();
    let parse_one = |part: &str| -> Result<DateComponent, String> {
        if day_of_week {
            if is_quartz_days_of_week(part) {
                Ok(DateComponent::Dow(parse_dow_quartz(part)?))
            } else {
                Ok(DateComponent::Bits(BitsField::parse_days_of_week(part)?))
            }
        } else if is_quartz_days_of_month(part) {
            Ok(DateComponent::Dom(parse_dom_quartz(part)?))
        } else {
            Ok(DateComponent::Bits(BitsField::parse_date(
                part,
                FieldType::DayOfMonth,
            )?))
        }
    };
    if parts.len() == 1 {
        Ok(DateField::Single(parse_one(parts[0])?))
    } else {
        let mut components = Vec::with_capacity(parts.len());
        for part in parts {
            components.push(parse_one(part)?);
        }
        Ok(DateField::Composite(components))
    }
}

fn last_day_of_month(t: NaiveDateTime) -> NaiveDateTime {
    let day = days_in_month_of(t);
    NaiveDateTime::new(
        NaiveDate::from_ymd_opt(t.year(), t.month(), day).unwrap_or(t.date()),
        t.time(),
    )
}

fn rollback_to_midnight(current: NaiveDateTime, result: NaiveDateTime) -> NaiveDateTime {
    if result.day() == current.day() {
        current
    } else {
        NaiveDateTime::new(result.date(), NaiveTime::MIN)
    }
}

fn last_weekday_of_month(t: NaiveDateTime) -> NaiveDateTime {
    let last = last_day_of_month(t);
    let dow = last.weekday().num_days_from_monday() + 1;
    let result = match dow {
        6 => last - Duration::days(1),
        7 => last - Duration::days(2),
        _ => last,
    };
    rollback_to_midnight(t, result)
}

fn weekday_nearest_to(t: NaiveDateTime, day_of_month: u32) -> Option<NaiveDateTime> {
    let mut temporal = t;
    let mut current = temporal.day();
    let mut dow = temporal.weekday().num_days_from_monday() + 1;
    let is_weekday = dow != 6 && dow != 7;
    if (current == day_of_month && is_weekday)
        || (dow == 5 && current + 1 == day_of_month)
        || (dow == 1 && current == day_of_month + 1)
        || (dow == 1 && day_of_month == 1 && current == 3)
    {
        return Some(temporal);
    }
    let mut count = 0usize;
    while count < MAX_ATTEMPTS {
        count += 1;
        if current == day_of_month {
            dow = temporal.weekday().num_days_from_monday() + 1;
            if dow == 6 {
                if day_of_month != 1 {
                    temporal -= Duration::days(1);
                } else {
                    temporal += Duration::days(2);
                }
            } else if dow == 7 {
                temporal += Duration::days(1);
            }
            return Some(NaiveDateTime::new(temporal.date(), NaiveTime::MIN));
        }
        temporal = elapse_until(temporal, FieldType::DayOfMonth, day_of_month)?;
        current = temporal.day();
    }
    None
}

fn last_in_month(t: NaiveDateTime, dow: u32) -> NaiveDateTime {
    let last = last_day_of_month(t);
    let last_dow = last.weekday().num_days_from_monday() + 1;
    let diff = (last_dow + 7 - dow) % 7;
    let result = last - Duration::days(diff as i64);
    rollback_to_midnight(t, result)
}

fn day_of_week_in_month(t: NaiveDateTime, ordinal: u32, dow: u32) -> NaiveDateTime {
    let first = NaiveDate::from_ymd_opt(t.year(), t.month(), 1).unwrap_or(t.date());
    let first_dow = first.weekday().num_days_from_monday() + 1;
    let diff = (dow + 7 - first_dow) % 7;
    let days = (ordinal as i64 - 1) * 7 + diff as i64;
    let result_date = first + Duration::days(days);
    let result = NaiveDateTime::new(result_date, t.time());
    rollback_to_midnight(t, result)
}

fn dom_next_or_same(quartz: &DomQuartz, t: NaiveDateTime) -> Option<NaiveDateTime> {
    let adjust = |temporal: NaiveDateTime| -> Option<NaiveDateTime> {
        match quartz {
            DomQuartz::LastDay => Some(rollback_to_midnight(temporal, last_day_of_month(temporal))),
            DomQuartz::LastWeekday => Some(rollback_to_midnight(
                temporal,
                last_weekday_of_month(temporal),
            )),
            DomQuartz::LastDayOffset(offset) => {
                let result = last_day_of_month(temporal) + Duration::days(*offset);
                Some(rollback_to_midnight(temporal, result))
            }
            DomQuartz::NearestWeekday(day) => weekday_nearest_to(temporal, *day),
        }
    };
    let result = adjust(t)?;
    if result < t {
        let rolled = FieldType::DayOfMonth.roll_forward(t)?;
        let adjusted = adjust(rolled)?;
        return FieldType::DayOfMonth.reset_lower(adjusted);
    }
    Some(result)
}

fn dow_next_or_same(quartz: &DowQuartz, t: NaiveDateTime) -> Option<NaiveDateTime> {
    let adjust = |temporal: NaiveDateTime| -> Option<NaiveDateTime> {
        match quartz {
            DowQuartz::Last(day) => Some(last_in_month(temporal, *day)),
            DowQuartz::Nth(day, ordinal) => {
                let mut current = temporal;
                for _ in 0..12 {
                    let result = day_of_week_in_month(current, *ordinal, *day);
                    if result.month() == current.month() {
                        return Some(result);
                    }
                    current = result;
                }
                None
            }
        }
    };
    let result = adjust(t)?;
    if result < t {
        let rolled = FieldType::DayOfMonth.roll_forward(t)?;
        let adjusted = adjust(rolled)?;
        return FieldType::DayOfWeek.reset_lower(adjusted);
    }
    Some(result)
}

/// A parsed legacy cron expression.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct CronExpression {
    seconds: BitsField,
    minutes: BitsField,
    hours: BitsField,
    days_of_month: DateField,
    months: BitsField,
    days_of_week: DateField,
}

impl CronExpression {
    pub fn parse(expression: &str) -> Result<Self, String> {
        let expression = resolve_macro(expression.trim());
        let fields: Vec<&str> = expression.split_whitespace().collect();
        if fields.len() != 6 {
            return Err(format!(
                "Cron expression must consist of 6 fields (found {} in \"{}\")",
                fields.len(),
                expression
            ));
        }
        let seconds = BitsField::parse(fields[0], FieldType::Second)?;
        let minutes = BitsField::parse(fields[1], FieldType::Minute)?;
        let hours = BitsField::parse(fields[2], FieldType::Hour)?;
        let days_of_month = parse_date_field(fields[3], false)?;
        let months = BitsField::parse(&replace_ordinals(fields[4], &MONTHS), FieldType::Month)?;
        let days_of_week = parse_date_field(&replace_ordinals(fields[5], &DAYS), true)?;
        Ok(Self {
            seconds,
            minutes,
            hours,
            days_of_month,
            months,
            days_of_week,
        })
    }

    fn next_or_same_internal(&self, mut t: NaiveDateTime) -> Option<NaiveDateTime> {
        t = self.days_of_week.next_or_same(t)?;
        t = self.months.next_or_same(t)?;
        t = self.days_of_month.next_or_same(t)?;
        t = self.hours.next_or_same(t)?;
        t = self.minutes.next_or_same(t)?;
        t = self.seconds.next_or_same(t)?;
        t.with_nanosecond(0)
    }

    /// legacy's `nextOrSame` (matching at or after the given instant).
    pub fn next_or_same(&self, t: NaiveDateTime) -> Option<NaiveDateTime> {
        let mut temporal = t;
        for _ in 0..MAX_ATTEMPTS {
            let result = self.next_or_same_internal(temporal)?;
            if result == temporal {
                return Some(result);
            }
            temporal = result;
        }
        None
    }

    /// The first matching whole second strictly after `after`.
    pub fn next_after(&self, after: NaiveDateTime) -> Option<NaiveDateTime> {
        let base = after
            .with_nanosecond(0)?
            .checked_add_signed(Duration::seconds(1))?;
        self.next_or_same(base)
    }
}

fn resolve_macro(expression: &str) -> String {
    for (name, replacement) in MACROS {
        if expression.eq_ignore_ascii_case(name) {
            return replacement.to_string();
        }
    }
    expression.to_string()
}

#[cfg(test)]
mod tests {
    use super::*;
    use chrono::NaiveDate;

    fn at(year: i32, month: u32, day: u32, hour: u32, minute: u32, second: u32) -> NaiveDateTime {
        NaiveDate::from_ymd_opt(year, month, day)
            .unwrap()
            .and_hms_opt(hour, minute, second)
            .unwrap()
    }

    fn next(expr: &str, from: NaiveDateTime) -> NaiveDateTime {
        CronExpression::parse(expr)
            .unwrap()
            .next_after(from)
            .unwrap()
    }

    #[test]
    fn plain_fields_match_like_legacy() {
        let from = at(2026, 12, 21, 8, 31, 0);
        assert_eq!(next("0 30 8 ? * 1", from), at(2026, 12, 28, 8, 30, 0));
        assert_eq!(next("0 30 8 ? * 7", from), at(2026, 12, 27, 8, 30, 0));
        assert_eq!(next("0 30 3 ? * 1-7", from), at(2026, 12, 22, 3, 30, 0));
        assert_eq!(next("0 0 0/3 ? * 1-7", from), at(2026, 12, 21, 9, 0, 0));
        assert_eq!(next("*/10 * * * * *", from), at(2026, 12, 21, 8, 31, 10));
        assert_eq!(
            next("0 0 9-17 * * MON-FRI", from),
            at(2026, 12, 21, 9, 0, 0)
        );
        assert_eq!(next("0 0 0 25 12 ?", from), at(2026, 12, 25, 0, 0, 0));
        assert_eq!(next("@hourly", from), at(2026, 12, 21, 9, 0, 0));
    }

    #[test]
    fn last_day_and_offset_forms() {
        let from = at(2025, 2, 1, 0, 0, 0);
        assert_eq!(next("0 0 0 L * *", from), at(2025, 2, 28, 0, 0, 0));
        assert_eq!(
            next("0 0 0 L * *", at(2024, 2, 1, 0, 0, 0)),
            at(2024, 2, 29, 0, 0, 0)
        );
        assert_eq!(next("0 0 0 L-3 * *", from), at(2025, 2, 25, 0, 0, 0));
        assert_eq!(
            next("0 0 0 LW * *", at(2025, 5, 1, 0, 0, 0)),
            at(2025, 5, 30, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 LW * *", at(2025, 8, 1, 0, 0, 0)),
            at(2025, 8, 29, 0, 0, 0)
        );
    }

    #[test]
    fn nearest_weekday_forms() {
        // 2025-11-15 is a Saturday -> Friday the 14th.
        assert_eq!(
            next("0 0 0 15W * *", at(2025, 11, 1, 0, 0, 0)),
            at(2025, 11, 14, 0, 0, 0)
        );
        // 2025-06-15 is a Sunday -> Monday the 16th.
        assert_eq!(
            next("0 0 0 15W * *", at(2025, 6, 1, 0, 0, 0)),
            at(2025, 6, 16, 0, 0, 0)
        );
        // 2025-03-01 is a Saturday -> Monday the 3rd (1W exception).
        assert_eq!(
            next("0 0 0 1W * *", at(2025, 3, 1, 0, 0, 0)),
            at(2025, 3, 3, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 1W * *", at(2025, 2, 1, 0, 0, 0)),
            at(2025, 2, 3, 0, 0, 0)
        );
    }

    #[test]
    fn nth_and_last_weekday_forms() {
        // Second Friday of December 2026 is the 11th.
        assert_eq!(
            next("0 0 0 ? * 5#2", at(2026, 12, 1, 0, 0, 0)),
            at(2026, 12, 11, 0, 0, 0)
        );
        // December 2026 only has four Fridays -> the fifth Friday is January 29, 2027.
        assert_eq!(
            next("0 0 0 ? * 5#5", at(2026, 12, 1, 0, 0, 0)),
            at(2027, 1, 29, 0, 0, 0)
        );
        // Last Friday of December 2026 is the 25th.
        assert_eq!(
            next("0 0 0 * * 5L", at(2026, 12, 1, 0, 0, 0)),
            at(2026, 12, 25, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 * * FRIL", at(2026, 12, 26, 0, 0, 0)),
            at(2027, 1, 29, 0, 0, 0)
        );
    }

    #[test]
    fn lists_mixing_quartz_and_plain_terms() {
        assert_eq!(
            next("0 0 0 1,L * *", at(2025, 2, 2, 0, 0, 0)),
            at(2025, 2, 28, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 1,L * *", at(2025, 2, 1, 0, 0, 0)),
            at(2025, 2, 28, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 ? * MON,FRIL", at(2026, 12, 25, 1, 0, 0)),
            at(2026, 12, 28, 0, 0, 0)
        );
    }

    #[test]
    fn leap_day_and_never_matching_expressions() {
        assert_eq!(
            next("0 0 0 29 2 *", at(2025, 1, 1, 0, 0, 0)),
            at(2028, 2, 29, 0, 0, 0)
        );
        assert!(
            CronExpression::parse("0 0 0 30 2 *")
                .unwrap()
                .next_after(at(2025, 1, 1, 0, 0, 0))
                .is_none()
        );
    }

    #[test]
    fn rejects_the_same_invalid_forms_as_legacy() {
        for expression in [
            "not a cron",
            "0 0 0 ? * 0-9",
            "0 0 0 ? * 1/0",
            "0 0 0 ? * L",
            "0 0 0 L-1L * *",
            "0 0 0 W * *",
            "0 0 0 ? * 5#0",
            "0 0 0 ? * 5#",
            "0 0 0 1-3-5 * *",
            "0 0 0 5W5 * *",
            "0 0 0 ? * * *",
            "",
        ] {
            assert!(
                CronExpression::parse(expression).is_err(),
                "expected error for {expression}"
            );
        }
    }

    #[test]
    fn weekday_seven_as_a_range_start_means_sunday() {
        // legacy rewrites 7-x to 0-x, so 7-1 is Sunday-Monday and 7-7 is Sunday.
        assert_eq!(
            next("0 0 0 ? * 7-7", at(2026, 12, 21, 0, 0, 0)),
            at(2026, 12, 27, 0, 0, 0)
        );
        assert_eq!(
            next("0 0 0 ? * 7-1", at(2026, 12, 21, 0, 0, 0)),
            at(2026, 12, 27, 0, 0, 0)
        );
    }
}
