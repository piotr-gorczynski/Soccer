#!/usr/bin/env python3
"""Read-only source resource audit; does not translate or edit Android files.

Run: python tools/audit-android-translations.py
Reports: mobile/build/translation-audit/{report.md,report.json}
Missing entries mean English fallback, not necessarily a visible/reachable screen.
Identical text and hardcoded text are review candidates, not proven defects.
"""
import collections
import json
import re
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'mobile/app/src'


def resources(source, locale=''):
    result = {}
    # Include every XML file, rather than only strings.xml. Android locale
    # qualifiers precede orientation/night/etc; those variants are tracked below.
    folder = 'values' + ('-' + locale if locale else '')
    for path in sorted((SRC / source / 'res' / folder).glob('*.xml')):
        tree = ET.parse(path)
        for node in tree.getroot():
            kind = node.tag if node.tag != 'item' else node.get('type')
            if kind not in ('string', 'plurals', 'string-array') or not node.get('name'):
                continue
            key = kind + '/' + node.get('name')
            text = ''.join(node.itertext()).strip()
            result[key] = {'text': text, 'path': str(path.relative_to(ROOT)),
                           'translatable': node.get('translatable') != 'false',
                           'items': {n.get('quantity', str(i)): ''.join(n.itertext()).strip()
                                     for i, n in enumerate(node)}}
    return result


def audit():
    manager = (SRC / 'main/java/piotr_gorczynski/soccer2/LanguageManager.java').read_text(encoding='utf-8')
    languages = sorted(set(re.findall(r'LANGUAGE_NAME_RES_IDS.put\("([a-z]+)"', manager)))
    output = {'languages': languages, 'flavors': {}, 'hardcoded_candidates': [],
              'qualified_value_folders': [], 'parse_errors': []}
    for path in SRC.glob('*/res/values-*'):
        if path.name[7:] not in languages:
            output['qualified_value_folders'].append(str(path.relative_to(ROOT)))
    for flavor in ('global', 'bangladesh'):
        base = {**resources('main'), **resources(flavor)}
        entry = {'base_count': len(base), 'missing': [], 'identical_candidates': [], 'empty': [],
                 'nonlinguistic_fallback': [], 'format_mismatches': []}
        for lang in languages:
            if lang == 'en':
                continue
            localized = {**resources('main', lang), **resources(flavor, lang)}
            for key, value in base.items():
                if not value['translatable'] or value['text'].startswith('@'):
                    continue
                row = {'language': lang, 'key': key, 'english': value['text'], 'base_path': value['path']}
                translated = localized.get(key)
                if translated is None:
                    # Ignore format specifiers, numbers and punctuation as prose.
                    prose = re.sub(r'%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]', '', value['text'])
                    target = 'missing' if any(c.isalpha() for c in prose) else 'nonlinguistic_fallback'
                    row['runtime_scope'] = 'global_only_age_gate' if key.startswith('string/global_age_') else 'shared_resources'
                    entry[target].append(row)
                elif not translated['text']:
                    entry['empty'].append(row)
                elif translated['text'] == value['text'] and re.search(r'[A-Za-z]{3}', value['text']):
                    entry['identical_candidates'].append({**row, 'localized_path': translated['path']})
                if translated and key.startswith('string/'):
                    # Indexed format contracts must survive translation; ignore %%.
                    fmt = r'%(\d+\$)[-#+ 0,(]*\d*(?:\.\d+)?([a-zA-Z])'
                    if sorted(re.findall(fmt, value['text'])) != sorted(re.findall(fmt, translated['text'])):
                        entry['format_mismatches'].append({**row, 'translated': translated['text']})
        output['flavors'][flavor] = entry
    # Deliberately limited to direct UI setters/Toast and literal XML attributes.
    # Dynamic, remote and WebView text requires separate inspection.
    ui = re.compile(r'\.(?:setText|setTitle|setMessage|setHint|setContentDescription|setPositiveButton|setNegativeButton|setNeutralButton)\s*\(\s*"([^"\n]+)"|Toast\.makeText\(\s*\w+\s*,\s*"([^"\n]+)"')
    xml = re.compile(r'android:(?:text|hint|contentDescription|title|summary)="([^"@?][^"]*)"')
    for source in ('main', 'global', 'bangladesh'):
        for path in sorted((SRC / source).rglob('*')):
            if path.suffix not in ('.java', '.kt', '.xml') or '/res/values' in path.as_posix():
                continue
            for line_no, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
                for match in (xml if path.suffix == '.xml' else ui).finditer(line):
                    text = next(v for v in match.groups() if v is not None)
                    if re.search(r'[A-Za-z]{2}', text):
                        output['hardcoded_candidates'].append({'path': str(path.relative_to(ROOT)), 'line': line_no, 'text': text})
    return output


def report(data):
    lines = ['# Android translation audit — Global / Bangladesh', '',
             'Source audit of main + market overlays, all string/plural/array XML files.',
             'Missing = no explicit locale resource; Android falls back to default English.',
             'This includes resources that may be unused or flavor-gated; it is not a screenshot/reachability test.',
             'Identical text may be an intentional name/brand/technical value. Review before translating.', '',
             'Global age gate resources exist in both merged resource sets but are runtime-disabled for Bangladesh.',
             'Languages: ' + ', '.join(data['languages']), '']
    for flavor, result in data['flavors'].items():
        lines += ['## ' + flavor, '', f"Base resources: {result['base_count']}; missing textual language/key pairs: {len(result['missing'])}; identical candidates: {len(result['identical_candidates'])}; empty: {len(result['empty'])}; format mismatches: {len(result['format_mismatches'])}.", '', '### Missing translations grouped by key', '']
        groups = collections.defaultdict(list)
        for row in result['missing']:
            groups[(row['key'], row['english'], row['base_path'])].append(row['language'])
        for (key, text, path), langs in sorted(groups.items()):
            lines += [f'- `{key}` — **{", ".join(langs)}**', '  - English: ' + text.replace('\n', ' '), '  - Source: `' + path + '`']
        lines += ['', '### Identical-to-English candidates', '']
        groups = collections.defaultdict(list)
        for row in result['identical_candidates']:
            groups[(row['key'], row['english'])].append(row['language'])
        for (key, text), langs in sorted(groups.items()):
            lines += [f'- `{key}` ({", ".join(langs)}): {text}']
        lines += ['', '### Indexed format mismatches (review)', '']
        for row in result['format_mismatches']:
            lines += [f"- `{row['key']}` ({row['language']}): {row['english']} → {row['translated']}"]
    lines += ['', '## Hardcoded UI candidates', '']
    for row in data['hardcoded_candidates']:
        lines += [f"- `{row['path']}:{row['line']}`: {row['text']}"]
    lines += ['', '## Limitations', '',
              'No semantic translation-quality verdict. No automatic translation. No backend/website/legal document translation audit.',
              'Conditional values folders: ' + ', '.join(data['qualified_value_folders']),
              'Source priorities audited: main < market. Environment/build-type resources require separate checks if they override text.',
              'Plural categories differ by language; this audit checks resource existence, not identical category sets.',
              'Direct UI literal detection is heuristic and does not cover every concatenation or remote string.']
    return '\n'.join(lines) + '\n'


if __name__ == '__main__':
    data = audit()
    destination = ROOT / 'mobile/build/translation-audit'
    destination.mkdir(parents=True, exist_ok=True)
    (destination / 'report.json').write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding='utf-8')
    (destination / 'report.md').write_text(report(data), encoding='utf-8')
    print(json.dumps({f: {'missing_pairs': len(v['missing']), 'missing_keys': len({r['key'] for r in v['missing']}),
                          'identical_pairs': len(v['identical_candidates'])} for f, v in data['flavors'].items()}))
    print(destination / 'report.md')
