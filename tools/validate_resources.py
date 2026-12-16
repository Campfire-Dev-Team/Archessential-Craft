"""Validate portable resource references and release metadata without starting Minecraft."""

import json
import os
from pathlib import Path
import re
import sys


ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / 'src/main/resources'


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f'Duplicate JSON key: {key}')
        result[key] = value
    return result


def main():
    errors = []
    properties = {}
    for line in (ROOT / 'gradle.properties').read_text(encoding='utf-8').splitlines():
        if '=' in line and not line.lstrip().startswith('#'):
            key, value = line.split('=', 1)
            properties[key.strip()] = value.strip()
    version = properties['mod_version']
    if not re.fullmatch(r'\d+\.\d+\.\d+(?:-[A-Za-z0-9.]+)?', version):
        errors.append(f'Invalid release version: {version}')
    if not (ROOT / f'docs/versions/{version}.md').is_file():
        errors.append(f'Missing docs/versions/{version}.md')
    if os.environ.get('REF_TYPE') == 'tag' and os.environ.get('REF_NAME') != f'v{version}':
        errors.append(f'Tag must equal v{version}')

    documents = {}
    for path in RESOURCES.rglob('*.json'):
        try:
            documents[path] = json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=unique_object)
        except (ValueError, UnicodeError) as exc:
            errors.append(f'{path.relative_to(ROOT)}: {exc}')

    assets = RESOURCES / 'assets' / properties['mod_id']
    langs = [documents.get(assets / f'lang/{locale}.json', {}) for locale in ('zh_cn', 'en_us')]
    if set(langs[0]) != set(langs[1]):
        errors.append(f'Language keys differ: {sorted(set(langs[0]) ^ set(langs[1]))}')

    def reference(value, kind, origin):
        if not isinstance(value, str) or not value.startswith(properties['mod_id'] + ':'):
            return
        relative = value.split(':', 1)[1]
        suffix = '.png' if kind == 'textures' else '.json'
        target = assets / kind / (relative + suffix)
        if not target.is_file():
            errors.append(f'{origin.relative_to(ROOT)}: missing {kind} reference {value}')

    def walk_models(value, origin):
        if isinstance(value, dict):
            reference(value.get('model'), 'models', origin)
            for child in value.values():
                walk_models(child, origin)
        elif isinstance(value, list):
            for child in value:
                walk_models(child, origin)

    for path, data in documents.items():
        if not isinstance(data, dict):
            continue
        if '/models/' in path.as_posix():
            reference(data.get('parent'), 'models', path)
            for value in data.get('textures', {}).values():
                reference(value, 'textures', path)
        if '/blockstates/' in path.as_posix():
            walk_models(data, path)
    if errors:
        print('\n'.join(errors), file=sys.stderr)
        return 1
    print(f'Validated {len(documents)} JSON resources and release {version}.')
    if os.environ.get('GITHUB_OUTPUT'):
        with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
            output.write(f'version={version}\n')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
