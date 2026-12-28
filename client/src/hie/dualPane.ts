/**
 * Responsive dual-pane split layout helper (iPhone Duo / fold / widescreen workbench).
 */
export function createDualPane(
  leftEl: HTMLElement,
  rightEl: HTMLElement,
  leftRatio = 0.44,
): HTMLDivElement {
  const root = document.createElement('div');
  const clamped = Math.min(0.72, Math.max(0.28, leftRatio));
  root.style.cssText = `display:grid;grid-template-columns:${(clamped * 100).toFixed(1)}% 1px 1fr;gap:0;width:100%;height:100%;min-height:0;`;

  const divider = document.createElement('div');
  divider.style.cssText = 'background:var(--hie-border,rgba(24,59,102,0.12));margin:8px 0;';

  leftEl.style.overflowY = 'auto';
  leftEl.style.paddingRight = '14px';
  rightEl.style.overflowY = 'auto';
  rightEl.style.paddingLeft = '14px';

  root.appendChild(leftEl);
  root.appendChild(divider);
  root.appendChild(rightEl);
  return root;
}
