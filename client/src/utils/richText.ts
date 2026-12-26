function escapeHtml(raw: string): string {
  return String(raw ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

/**
 * 4-color semantic highlighter for Java exam notes:
 *  - `code`   -> sky blue (syntax / API / identifier)
 *  - **key**  -> amber gold (must-know exam point / rule)
 *  - ==warn== -> rose red (common trap / forbidden syntax)
 *  - ++ok++   -> emerald green (correct rule / scoring answer)
 */
export function renderRichText(text: string): string {
  const safe = escapeHtml(text)
  const codeTokens: string[] = []
  const withPlaceholders = safe.replace(/`([^`]+)`/g, (_m, inner: string) => {
    const idx = codeTokens.length
    codeTokens.push(`<code class="jc-hl-code">${inner}</code>`)
    return `\u0000CODE${idx}\u0000`
  })
  const styled = withPlaceholders
    .replace(/\*\*(.+?)\*\*/g, '<strong class="jc-hl-amber">$1</strong>')
    .replace(/==(.+?)==/g, '<strong class="jc-hl-rose">$1</strong>')
    .replace(/\+\+(.+?)\+\+/g, '<strong class="jc-hl-emerald">$1</strong>')
  return styled.replace(/\u0000CODE(\d+)\u0000/g, (_m, idx: string) => codeTokens[Number(idx)] ?? '')
}

export function stripRichMarkers(text: string): string {
  return String(text ?? '')
    .replace(/\*\*|==|\+\+|`/g, '')
}
