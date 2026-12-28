import { HieCurves } from './physics.js';

/**
 * Adaptive width auto-fit observer for PC/Web panels.
 * Automatically scales wide children down smoothly with `EASE_IOS` whenever container shrinks.
 */
export function attachAdaptiveWidth(
  container: HTMLElement,
  child: HTMLElement,
  minScale = 0.62,
): () => void {
  const apply = () => {
    const availW = container.clientWidth;
    const natW = child.scrollWidth;
    if (availW <= 0 || natW <= 0) return;
    const scale = natW > availW ? Math.max(minScale, Math.min(1, availW / natW)) : 1;
    child.style.transformOrigin = '0 0';
    child.style.transition = `transform 0.32s ${HieCurves.EASE_IOS}`;
    child.style.transform = `scale(${scale.toFixed(4)})`;
    container.style.height = `${Math.ceil(child.offsetHeight * scale)}px`;
  };
  const ro = new ResizeObserver(apply);
  ro.observe(container);
  apply();
  return () => ro.disconnect();
}
