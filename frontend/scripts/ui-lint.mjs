import { readdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const sourceRoot = path.join(root, 'src', 'app');
const ignoredBusinessNumbers = path.join(sourceRoot, 'config', 'store-policy.ts');
const violations = [];

async function walk(directory) {
  const files = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const absolute = path.join(directory, entry.name);
    if (entry.isDirectory()) files.push(...await walk(absolute));
    else if (!entry.name.endsWith('.spec.ts')) files.push(absolute);
  }
  return files;
}

function report(file, line, rule, excerpt = '') {
  const relative = path.relative(root, file).replaceAll('\\', '/');
  violations.push(`${relative}${line ? `:${line}` : ''} [${rule}]${excerpt ? ` ${excerpt.trim().slice(0, 180)}` : ''}`);
}

const files = await walk(sourceRoot);
for (const file of files) {
  if (file.endsWith('.global.scss')) report(file, 0, 'global stylesheet');
  if (/components[\\/]admin[\\/]/.test(file) && file.endsWith('.ts')) {
    const text = await readFile(file, 'utf8');
    for (const match of text.matchAll(/Record\s*<\s*string\s*,\s*any\s*>/g)) {
      report(file, text.slice(0, match.index).split(/\r?\n/).length, 'untyped admin record', match[0]);
    }
  }
}
const linesByFile = new Map();
const contentByFile = new Map();
const globalPattern = /[\u2190-\u21FF\u2300-\u23FF\u25A0-\u27BF\u2B00-\u2BFF]|&#(?:8594|9829|9825|9733);|\b(?:kicker|eyebrow|overline)\b|nav-line-|announcement-bar|cta-yellow|prime-accent/i;

for (const file of files) {
  const text = await readFile(file, 'utf8');
  contentByFile.set(file, text);
  const lines = text.split(/\r?\n/);
  linesByFile.set(file, lines);
  for (let index = 0; index < lines.length; index += 1) {
    const line = lines[index];
    if (globalPattern.test(line)) report(file, index + 1, 'legacy-label/icon/token', line);
    globalPattern.lastIndex = 0;
    if (/\.html$|\.scss$|\.ts$/.test(file) && line.length > 160) report(file, index + 1, 'line > 160 chars', `${line.length} chars`);
    if (/\.scss$/.test(file) && /gradient/i.test(line)) report(file, index + 1, 'gradient', line);
    if (/\.scss$/.test(file) && /text-transform\s*:\s*uppercase/i.test(line)) report(file, index + 1, 'uppercase transform', line);
    if (file !== ignoredBusinessNumbers && /\b(?:499|50000|49|999)\b/.test(line)) report(file, index + 1, 'hardcoded business value', line);
  }
}

const htmlFiles = files.filter((file) => file.endsWith('.html'));
let cardUses = 0;
for (const file of htmlFiles) {
  const html = contentByFile.get(file);
  cardUses += [...html.matchAll(/class\s*=\s*["'][^"']*(?:^|\s)card(?:\s|$)[^"']*["']/g)].length;

  const withoutComments = html.replace(/<!--[\s\S]*?-->/g, '');
  const visibleText = withoutComments
    .replace(/\{\{[\s\S]*?\}\}/g, ' ')
    .replace(/@(?:if|for|switch)\s*\([^{}]*\)\s*\{/g, ' ')
    .replace(/@else\s+if\s*\([^{}]*\)\s*\{|@(?:else|empty|default)\s*\{/g, ' ')
    .replace(/<(?:[^>"']|"[^"]*"|'[^']*')*>/g, ' ')
    .replace(/&nbsp;|&#160;/gi, ' ');
  for (const match of visibleText.matchAll(/\bcart\b/gi)) {
    report(file, visibleText.slice(0, match.index).split(/\r?\n/).length, 'visible cart vocabulary', match[0]);
  }
  for (const match of withoutComments.matchAll(/<select\b[^>]*>/gi)) {
    if (!/\bclass\s*=\s*["'][^"']*\bshared-control\b[^"']*["']/i.test(match[0])) {
      report(file, withoutComments.slice(0, match.index).split(/\r?\n/).length, 'select missing shared-control');
    }
  }
  for (const match of withoutComments.matchAll(/\bLoading\s+[^.!?\n]*(?:\.\.\.|…)/gi)) {
    report(file, withoutComments.slice(0, match.index).split(/\r?\n/).length, 'loading sentence', match[0]);
  }
  for (const match of withoutComments.matchAll(/class\s*=\s*["'][^"']*summary-(?:line|total)[^"']*["'][^>]*>([\s\S]*?)<\/[^>]+>/gi)) {
    const text = match[1].replace(/\{\{[\s\S]*?\}\}/g, ' ').replace(/<[^>]*>/g, ' ').trim();
    if (/(?:^|\s)[^\n]*:\s*$/.test(text)) {
      report(file, withoutComments.slice(0, match.index).split(/\r?\n/).length, 'summary label ends with colon', text);
    }
  }
}
if (cardUses > 25) report(path.join(sourceRoot, '...'), 0, `class="card" used ${cardUses} times (max 25)`);

const indexPath = path.join(root, 'src', 'index.html');
const stylesPath = path.join(root, 'src', 'styles.scss');
const indexHtml = await readFile(indexPath, 'utf8');
const styles = await readFile(stylesPath, 'utf8');
const loadedFonts = [...indexHtml.matchAll(/family=([^&"']+)/g)].flatMap((match) => match[1].split('|')).map((font) => decodeURIComponent(font.split(':')[0].replaceAll('+', ' ')));
for (const font of loadedFonts) {
  const cssFontName = font.replace(/["']/g, '');
  if (!styles.includes(cssFontName)) report(indexPath, 0, `loaded font unused in styles.scss: ${cssFontName}`);
}

if (violations.length) {
  console.error(`UI lint failed with ${violations.length} violation(s):`);
  for (const violation of violations) console.error(` - ${violation}`);
  process.exitCode = 1;
} else {
  console.log(`UI lint passed (${files.length} source files checked).`);
}
