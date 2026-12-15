import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js/lib/core'
import javascript from 'highlight.js/lib/languages/javascript'
import typescript from 'highlight.js/lib/languages/typescript'
import java from 'highlight.js/lib/languages/java'
import python from 'highlight.js/lib/languages/python'
import sql from 'highlight.js/lib/languages/sql'
import bash from 'highlight.js/lib/languages/bash'
import json from 'highlight.js/lib/languages/json'
import xml from 'highlight.js/lib/languages/xml'
import css from 'highlight.js/lib/languages/css'
import yaml from 'highlight.js/lib/languages/yaml'

hljs.registerLanguage('javascript', javascript)
hljs.registerLanguage('js', javascript)
hljs.registerLanguage('typescript', typescript)
hljs.registerLanguage('ts', typescript)
hljs.registerLanguage('java', java)
hljs.registerLanguage('python', python)
hljs.registerLanguage('py', python)
hljs.registerLanguage('sql', sql)
hljs.registerLanguage('bash', bash)
hljs.registerLanguage('sh', bash)
hljs.registerLanguage('shell', bash)
hljs.registerLanguage('json', json)
hljs.registerLanguage('xml', xml)
hljs.registerLanguage('html', xml)
hljs.registerLanguage('css', css)
hljs.registerLanguage('yaml', yaml)
hljs.registerLanguage('yml', yaml)

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true
})

md.renderer.rules.fence = (tokens, idx) => {
  const token = tokens[idx]
  const lang = (token.info || '').trim().split(/\s+/)[0].toLowerCase()
  const rawCode = token.content || ''

  let highlighted = ''
  if (lang && hljs.getLanguage(lang)) {
    try {
      highlighted = hljs.highlight(rawCode, { language: lang, ignoreIllegals: true }).value
    } catch {
      highlighted = md.utils.escapeHtml(rawCode)
    }
  } else {
    highlighted = md.utils.escapeHtml(rawCode)
  }

  const langLabel = lang ? md.utils.escapeHtml(lang) : 'text'
  const encodedCode = encodeURIComponent(rawCode)
  return (
    `<div class="md-code-block">` +
    `<div class="md-code-header">` +
    `<span class="md-code-lang">${langLabel}</span>` +
    `<button type="button" class="md-copy-btn" data-code="${encodedCode}">复制代码</button>` +
    `</div>` +
    `<pre class="hljs"><code>${highlighted}</code></pre>` +
    `</div>`
  )
}

export function renderMarkdown(text) {
  if (!text) {
    return ''
  }
  return md.render(String(text))
}

export async function handleMarkdownClick(event) {
  const btn = event.target?.closest?.('.md-copy-btn')
  if (!btn) {
    return
  }
  const code = decodeURIComponent(btn.dataset.code || '')
  try {
    await navigator.clipboard.writeText(code)
    btn.textContent = '已复制'
    setTimeout(() => {
      btn.textContent = '复制代码'
    }, 1500)
  } catch {
    btn.textContent = '复制失败'
  }
}
