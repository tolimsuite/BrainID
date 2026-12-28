"""Small shared utility helpers (time formatting/parsing, now coercion)."""

from __future__ import annotations

import calendar
import datetime as _datetime
import math
import re
from typing import Any, Callable, Optional

_ISO8601_RE = re.compile(
    r"^(\d{4})-(\d{2})-(\d{2})[Tt ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?([Zz]|[+-]\d{2}:?\d{2})?$"
)


def resolve_now(clock: Callable[[], float], now: Optional[float] = None) -> float:
    return clock() if now is None else now


def format_utc_instant(now: float, *, millis: bool = False) -> str:
    """Format a unix timestamp as UTC ISO-8601 (e.g. 2026-01-01T00:00:00Z)."""
    dt = _datetime.datetime.fromtimestamp(now, tz=_datetime.timezone.utc)
    if millis:
        return dt.strftime("%Y-%m-%dT%H:%M:%S.") + f"{dt.microsecond // 1000:03d}Z"
    return dt.strftime("%Y-%m-%dT%H:%M:%SZ")


def parse_iso8601_utc(value: Any) -> float:
    """Parse an ISO-8601/RFC3339 timestamp into unix seconds; raise ValueError if invalid."""
    if not isinstance(value, str):
        raise ValueError("invalid timestamp")
    match = _ISO8601_RE.match(value.strip())
    if not match:
        raise ValueError("invalid timestamp")
    year, month, day, hour, minute, second = (int(match.group(i)) for i in range(1, 7))
    fraction = match.group(7) or ""
    zone = match.group(8) or "Z"
    microsecond = int((fraction + "000000")[:6]) if fraction else 0
    if zone in ("Z", "z"):
        tz = _datetime.timezone.utc
    else:
        sign = 1 if zone[0] == "+" else -1
        digits = zone[1:].replace(":", "")
        offset_hours = int(digits[:2])
        offset_minutes = int(digits[2:4])
        tz = _datetime.timezone(
            sign * _datetime.timedelta(hours=offset_hours, minutes=offset_minutes)
        )
    try:
        dt = _datetime.datetime(
            year, month, day, hour, minute, second, microsecond, tzinfo=tz
        )
    except ValueError:
        raise ValueError("invalid timestamp") from None
    return dt.timestamp()


def is_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(float(value))
    )


def safe_compact_text(value: Any, limit: int = 300) -> str:
    if value is None:
        return ""
    return str(value)[:limit]


def monotonic_time() -> float:
    return _datetime.datetime.now(tz=_datetime.timezone.utc).timestamp()


def days_to_seconds(days: int) -> int:
    return int(days) * 86400


def calendar_timegm(struct_tuple) -> int:
    return calendar.timegm(struct_tuple)
