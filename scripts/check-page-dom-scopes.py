#!/usr/bin/env python3
"""Find static data-attribute selectors that search outside their owning DOM scope.

Dynamic templates and selectors are intentionally not treated as missing elements.
This is a source contract check, not a replacement for browser smoke tests.
"""
from html.parser import HTMLParser
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1] / 'src/main/app'
VOID = set('area base br col embed hr img input link meta param source track wbr'.split())

class Template(HTMLParser):
    def __init__(self, text):
        super().__init__()
        self.stack = []
        self.nodes = []
        self.feed(text)

    def handle_starttag(self, tag, attrs):
        attributes = dict(attrs)
        for name in re.findall(r'(data-[\w-]+)=', attributes.get('th:attr', '')):
            attributes[name] = ''
        node = (tag, attributes, tuple(self.stack))
        self.nodes.append(node)
        if tag not in VOID:
            self.stack.append(len(self.nodes) - 1)

    def handle_startendtag(self, tag, attrs):
        self.nodes.append((tag, dict(attrs), tuple(self.stack)))

    def handle_endtag(self, tag):
        for i in range(len(self.stack) - 1, -1, -1):
            if self.nodes[self.stack[i]][0] == tag:
                del self.stack[i:]
                break

binding = re.compile(r"\b(?:const|let)\s+(\w+)\s*=\s*(\w+)\??\.querySelector\(['\"]\[(data-[\w-]+)\]['\"]\)")
query = re.compile(r"\b(\w+)\??\.querySelector(?:All)?\(['\"]\[(data-[\w-]+)\]['\"]\)")
errors = []
pages = 0
queries = 0
for script in sorted(ROOT.glob('*/*.js')):
    templates = [Template(p.read_text()) for p in script.parent.glob('*.html')]
    if not templates:
        continue
    pages += 1
    source = script.read_text()
    roots = {m[1]: m[3] for m in binding.finditer(source)}
    for match in query.finditer(source):
        owner, target = match.groups()
        if owner not in roots:
            continue
        root_attr = roots[owner]
        for template in templates:
            nodes = template.nodes
            parents = [i for i, node in enumerate(nodes) if root_attr in node[1]]
            targets = [node for node in nodes if target in node[1]]
            if not parents or not targets:
                continue
            queries += 1
            if not any(parent in node[2] for parent in parents for node in targets):
                line = source[:match.start()].count('\n') + 1
                errors.append(f'{script.relative_to(ROOT)}:{line}: [{target}] is outside {owner} [{root_attr}]')
print(f'Checked {pages} page scripts and {queries} static scoped selector contracts.')
for error in errors:
    print(error)
print(f'{len(errors)} scope mismatches found.')
sys.exit(bool(errors))
