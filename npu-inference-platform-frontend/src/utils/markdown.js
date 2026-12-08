import { Marked } from 'marked'

function escapeHtml(text) {
  return String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function escapeAttr(text) {
  return escapeHtml(text).replace(/`/g, '&#96;')
}

const renderer = {
  code({ text, lang }) {
    const rawLang = (lang || '').trim().split(/\s+/)[0] || ''
    const displayLang = rawLang || 'text'
    const langClass = rawLang ? `language-${rawLang.replace(/[^a-zA-Z0-9_-]/g, '')}` : ''
    return `<div class="md-code-block"><div class="md-code-header"><span class="md-code-lang">${escapeHtml(displayLang)}</span><button type="button" class="md-copy-btn" data-copy-code="true">复制</button></div><pre><code${langClass ? ` class="${escapeAttr(langClass)}"` : ''}>${escapeHtml(text)}</code></pre></div>`
  },
  link({ href, title, tokens }) {
    const inner = this.parser.parseInline(tokens)
    const rawHref = (href || '').trim()
    const safe = /^(https?:\/\/|\/|#)/i.test(rawHref)
    if (!safe) {
      return `<span>${inner}</span>`
    }
    const titleAttr = title ? ` title="${escapeAttr(title)}"` : ''
    return `<a href="${escapeAttr(rawHref)}" target="_blank" rel="noopener noreferrer"${titleAttr}>${inner}</a>`
  }
}

const markedInstance = new Marked({
  gfm: true,
  breaks: true
})
markedInstance.use({ renderer })

function sanitizeHtml(html) {
  if (!html) return ''
  return html
    .replace(/<(script|iframe|object|embed|style|link|meta|base)\b[^>]*>[\s\S]*?<\/\1>/gi, '')
    .replace(/<(script|iframe|object|embed|style|link|meta|base)\b[^>]*\/?>/gi, '')
    .replace(/\s+on[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, '')
    .replace(/\s+(href|src|xlink:href|formaction)\s*=\s*(["'])\s*(?:javascript:|vbscript:|data:text\/html)[\s\S]*?\2/gi, ' $1="#"')
}

/**
 * Fix CommonMark bold flanking failures on CJK punctuation boundaries (e.g., `中文**「重点」**说明` or `**重要：**内容`)
 * only within HTML text nodes outside `<pre>`, `<code>`, and tags.
 */
function fixCjkUnparsedEmphasis(html) {
  if (!html) return ''
  const parts = html.split(/(<pre\b[\s\S]*?<\/pre>|<code\b[\s\S]*?<\/code>|<[^>]+>)/gi)
  return parts
    .map((segment) => {
      if (!segment || segment.startsWith('<')) return segment
      let updated = segment.replace(/(^|[^*\\])\*\*([^*\n]{1,160}?)\*\*(?!\*)/g, (_, prefix, inner) => {
        const trimmed = inner.trim()
        return trimmed ? `${prefix}<strong>${trimmed}</strong>` : `${prefix}**${inner}**`
      })
      updated = updated.replace(/(^|[\u4e00-\u9fff「（【《‘“])\*([^\s*\n][^*\n]{0,80}?[^\s*\n]|[^\s*\n])\*(?=$|[\u4e00-\u9fff」）】》’”，。、：；！？])/g, (_, prefix, inner) => {
        return `${prefix}<em>${inner}</em>`
      })
      return updated
    })
    .join('')
}

/**
 * Normalize accidental space padding around `** ... **` outside code fences/spans
 * so `marked` parses headings, lists, and emphasis cleanly.
 */
function preprocessMarkdown(source) {
  const codePlaceholders = []
  const textWithPlaceholders = String(source)
    .replace(/```[\s\S]*?```|~~~[\s\S]*?~~~/g, (match) => {
      const idx = codePlaceholders.push(match) - 1
      return `\uE000CODE_${idx}\uE001`
    })
    .replace(/`[^`\n]+`/g, (match) => {
      const idx = codePlaceholders.push(match) - 1
      return `\uE000CODE_${idx}\uE001`
    })

  const normalized = textWithPlaceholders.replace(/\*\*[ \t]+([^\n*]+?)[ \t]+\*\*/g, '**$1**')

  return normalized.replace(/\uE000CODE_(\d+)\uE001/g, (_, idx) => codePlaceholders[Number(idx)])
}

export function renderMarkdown(source) {
  if (!source) return ''
  const preprocessed = preprocessMarkdown(source)
  const rawHtml = markedInstance.parse(preprocessed)
  const fixedHtml = fixCjkUnparsedEmphasis(rawHtml)
  return sanitizeHtml(fixedHtml)
}

export async function handleMarkdownClick(event) {
  const btn = event?.target?.closest?.('.md-copy-btn[data-copy-code="true"]')
  if (!btn) return
  const block = btn.closest('.md-code-block')
  const codeText = block?.querySelector('pre > code')?.textContent ?? ''
  if (!codeText) return

  try {
    await navigator.clipboard.writeText(codeText)
    btn.textContent = '已复制'
    btn.classList.add('is-copied')
    setTimeout(() => {
      btn.textContent = '复制'
      btn.classList.remove('is-copied')
    }, 1600)
  } catch {
    btn.textContent = '复制失败'
    setTimeout(() => {
      btn.textContent = '复制'
    }, 1600)
  }
}
