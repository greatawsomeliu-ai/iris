/**
 * Lightweight chat text formatting for assistant/user bubbles.
 * - **bold** and `inline` / 'inline' -> <strong>
 * - strip internal ids like (fileId=95)
 * - escape HTML; keep newlines
 */
export function formatChatHtml(source: string | null | undefined): string {
  if (!source) return ''
  const text = stripInternalMeta(source)
  const parts: string[] = []
  const re = /\*\*([^*]+?)\*\*|`([^`]+?)`|'([^'\n]{1,200})'/g
  let last = 0
  let match: RegExpExecArray | null
  while ((match = re.exec(text)) !== null) {
    parts.push(nl(escapeHtml(text.slice(last, match.index))))
    const inner = match[1] ?? match[2] ?? match[3] ?? ''
    parts.push(`<strong>${escapeHtml(inner)}</strong>`)
    last = match.index + match[0].length
  }
  parts.push(nl(escapeHtml(text.slice(last))))
  return parts.join('')
}

export function stripInternalMeta(source: string): string {
  return localizeDocTypeCodes(
    source
      // Hide model-emitted tool-call XML / fake function markup.
      .replace(/<\s*tool_call\b[^>]*>[\s\S]*?<\s*\/\s*tool_call\s*>/gi, '')
      .replace(/<\s*function\b[^>]*>[\s\S]*?<\s*\/\s*function\s*>/gi, '')
      .replace(/<\s*tool_request\b[^>]*>[\s\S]*?<\s*\/\s*tool_request\s*>/gi, '')
      .replace(/<\s*\/?\s*parameter\b[^>]*>/gi, '')
      .replace(/<\s*tool_call\b[\s\S]*$/gi, '')
      .replace(/<\s*function\b[\s\S]*$/gi, '')
      .replace(/[（(]\s*fileId\s*[=：:]\s*\d+\s*[）)]/gi, '')
      .replace(/[（(]\s*documentId\s*[=：:]\s*\d+\s*[）)]/gi, '')
      .replace(/\bfileId\s*[=：:]\s*\d+/gi, '')
      .replace(/\bdocumentId\s*[=：:]\s*\d+/gi, '')
      .replace(/[（(]\s*docType\s*[）)]/gi, '')
      .replace(/[（(]\s*fileId\s*[）)]/gi, '')
      .replace(/[（(]\s*documentId\s*[）)]/gi, '')
      .replace(/[（(]\s*accessUrl\s*[）)]/gi, '')
      // Leftover empty parens after id strip, e.g. "file.pdf ()"
      .replace(/[（(]\s*[）)]/g, '')
      // Only collapse true repeated filler — do NOT split on "." (breaks 1. 2. / .pdf)
      .replace(
        /((?:好的[，,]?)?(?:我先识别|让我先|我需要先了解)[^。！？\n]{0,40}[。！？]?)\s*\1+/g,
        '$1',
      )
      .replace(/[ \t]{2,}/g, ' ')
      .replace(/[ \t]+\n/g, '\n')
      .replace(/\n{3,}/g, '\n\n')
      .trim(),
  )
}

/** Map stored English docType codes to Chinese labels in chat bubbles. */
const DOC_TYPE_LABELS: Record<string, string> = {
  GENERAL: '通用',
  CONTRACT: '合同',
  REPORT: '报告',
}

export function localizeDocTypeCodes(source: string): string {
  let out = source
  for (const [code, label] of Object.entries(DOC_TYPE_LABELS)) {
    out = out.replace(new RegExp(`\\b${code}\\b`, 'gi'), label)
  }
  return out
}

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function nl(text: string): string {
  return text.replace(/\r\n|\r|\n/g, '<br>')
}
