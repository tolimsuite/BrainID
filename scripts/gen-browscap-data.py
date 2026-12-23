#!/usr/bin/env python3
"""Project the browscap rules bundled with browscap-legacy 1.5.1 into the
brainid-audit user-agent ruleset.

Input: browscap_sorted.csv extracted from browscap-6001008.zip (the resource
bundled in com.blueconic:browscap-legacy:1.5.1). Output: zlib-compressed text:
  line 1: number of capability tuples
  next N lines: browser, browserType, browserMajorVersion, platform,
                platformVersion, deviceType joined by \x1f
  remaining lines: capId, requires mask (hex), pattern joined by \x1f

The requires mask mirrors browscap-legacy's UserAgentParserImpl.COMMON filters and
FILTER_PREFIXES so the Rust matcher can skip irrelevent rules the same way.
"""
import csv
import re
import sys
import zlib

COMMON = [
    '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'profile', 'player',
    'compatible', 'android', 'google', 'tab', 'transformer', 'lenovo', 'micro',
    'edge', 'safari', 'opera', 'chrome', 'firefox', 'msie', 'chromium',
    'cpu os ', 'cpu iphone os ', 'windows nt ', 'mac os x ', 'linux', 'bsd',
    'windows phone', 'iphone', 'pad', 'blackberry', 'nokia', 'alcatel',
    'ucbrowser', 'mobile', 'ie', 'mercury', 'samsung', 'browser', 'wow64',
    'silk', 'lunascape', 'crios', 'epiphany', 'konqueror', 'version', 'rv:',
    'build', 'bot', 'like gecko', 'applewebkit', 'trident', 'mozilla',
    'windows nt 4', 'windows nt 5.0', 'windows nt 5.1', 'windows nt 5.2',
    'windows nt 6.0', 'windows nt 6.1', 'windows nt 6.2', 'windows nt 6.3',
    'windows nt 10.0', 'android?4.0', 'android?4.1', 'android?4.2',
    'android?4.3', 'android?4.4', 'android?2.3', 'android?5',
]
FILTER_PREFIXES = ['mozilla/5.0', 'mozilla/4']
FIELDS = [5, 6, 11, 13, 14, 43]


def literal_requires(literal, value):
    """com.blueconic.browscap.impl.Literal.requires."""
    if len(value) == 1:
        return value in literal
    if len(value) > len(literal):
        return False
    return value in literal


def pattern_parts(pattern):
    parts = []
    literal = ''
    for ch in pattern:
        if ch == '*':
            if literal:
                parts.append(literal)
                literal = ''
            parts.append('*')
        else:
            literal += ch
    if literal:
        parts.append(literal)
    return parts


def rule_shape(pattern):
    parts = pattern_parts(pattern)
    if len(parts) == 1:
        if parts[0] == '*':
            return None, [], None
        return parts[0], None, None
    suffixes = list(parts)
    prefix = None
    if parts[0] != '*':
        prefix = parts[0]
        suffixes.pop(0)
    postfix = None
    if parts[-1] != '*':
        postfix = parts[-1]
        suffixes.pop()
    suffixes = [part for part in suffixes if part != '*']
    return prefix, suffixes, postfix


def requires_mask(pattern):
    prefix, suffixes, postfix = rule_shape(pattern)
    literals = [part for part in ([prefix] + (suffixes or []) + [postfix]) if part]
    mask = 0
    for index, common in enumerate(COMMON):
        if any(literal_requires(part, common) for part in literals):
            mask |= 1 << index
    if prefix is not None:
        for offset, item in enumerate(FILTER_PREFIXES):
            if prefix.startswith(item):
                mask |= 1 << (len(COMMON) + offset)
    return mask


def main():
    if len(sys.argv) != 3:
        print('usage: gen-browscap-data.py <browscap_sorted.csv> <output.z>', file=sys.stderr)
        return 2
    source, output = sys.argv[1], sys.argv[2]
    caps = {}
    cap_lines = []
    rules = []
    with open(source, newline='', encoding='utf-8') as handle:
        for row in csv.reader(handle):
            if len(row) <= 47:
                continue
            pattern = (row[0] or '').strip().lower()
            if '**' in pattern:
                pattern = re.sub(r'\*+', '*', pattern)
            if pattern == '*':
                values = ('Default Browser', 'Default Browser', 'Unknown', 'Unknown', 'Unknown', 'Unknown')
            else:
                values = tuple((row[index] or '').strip() or 'Unknown' for index in FIELDS)
            cap_id = caps.get(values)
            if cap_id is None:
                cap_id = len(cap_lines)
                caps[values] = cap_id
                cap_lines.append('\x1f'.join(values))
            rules.append((cap_id, requires_mask(pattern), pattern))
    body = ['%d' % len(cap_lines)]
    body.extend(cap_lines)
    body.extend('%d\x1f%x\x1f%s' % rule for rule in rules)
    data = ('\n'.join(body) + '\n').encode('utf-8')
    with open(output, 'wb') as handle:
        handle.write(zlib.compress(data, 9))
    print('wrote %s: %d rules, %d capabilities, %d compressed bytes' % (output, len(rules), len(cap_lines), len(zlib.compress(data, 9))))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
