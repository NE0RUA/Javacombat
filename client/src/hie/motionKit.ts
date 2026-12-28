/**
 * Apple Face ID-inspired emerald circle + checkmark SVG animation for PC/Web.
 * Phase 1 (0..44%): circular stroke sweeps with soft tinted interior fill.
 * Phase 2 (34..78%): single green checkmark draws smoothly.
 * Phase 3 (70..100%): micro-spring pop + single outward green pulse ring.
 */
export function createFaceIdCheckmark(
  container: HTMLElement,
  size = 72,
  emeraldHex = '#30D158',
): { play: () => void; destroy: () => void } {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('width', String(size));
  svg.setAttribute('height', String(size));
  svg.setAttribute('viewBox', '0 0 80 80');
  svg.style.overflow = 'visible';

  const pulse = document.createElementNS(ns, 'circle');
  pulse.setAttribute('cx', '40');
  pulse.setAttribute('cy', '40');
  pulse.setAttribute('r', '32');
  pulse.setAttribute('fill', 'none');
  pulse.setAttribute('stroke', emeraldHex);
  pulse.setAttribute('stroke-width', '2.5');
  pulse.style.opacity = '0';

  const bgRing = document.createElementNS(ns, 'circle');
  bgRing.setAttribute('cx', '40');
  bgRing.setAttribute('cy', '40');
  bgRing.setAttribute('r', '32');
  bgRing.setAttribute('fill', 'rgba(48, 209, 88, 0.12)');
  bgRing.setAttribute('stroke', 'rgba(48, 209, 88, 0.22)');
  bgRing.setAttribute('stroke-width', '4');

  const circLen = 2 * Math.PI * 32;
  const ring = document.createElementNS(ns, 'circle');
  ring.setAttribute('cx', '40');
  ring.setAttribute('cy', '40');
  ring.setAttribute('r', '32');
  ring.setAttribute('fill', 'none');
  ring.setAttribute('stroke', emeraldHex);
  ring.setAttribute('stroke-width', '4');
  ring.setAttribute('stroke-linecap', 'round');
  ring.setAttribute('stroke-dasharray', String(circLen));
  ring.setAttribute('stroke-dashoffset', String(circLen));
  ring.setAttribute('transform', 'rotate(-90 40 40)');

  const checkLen = 58;
  const check = document.createElementNS(ns, 'path');
  check.setAttribute('d', 'M24 41 L35 52 L56 29');
  check.setAttribute('fill', 'none');
  check.setAttribute('stroke', emeraldHex);
  check.setAttribute('stroke-width', '4.8');
  check.setAttribute('stroke-linecap', 'round');
  check.setAttribute('stroke-linejoin', 'round');
  check.setAttribute('stroke-dasharray', String(checkLen));
  check.setAttribute('stroke-dashoffset', String(checkLen));

  svg.append(pulse, bgRing, ring, check);
  container.appendChild(svg);

  let rafId: number | null = null;
  const easeOut = (t: number) => 1 - Math.pow(1 - Math.min(1, Math.max(0, t)), 3);

  const play = () => {
    if (rafId !== null) cancelAnimationFrame(rafId);
    const t0 = performance.now();
    const dur = 800;
    const step = (now: number) => {
      const p = Math.min(1, (now - t0) / dur);
      const rT = easeOut(p / 0.44);
      const cT = easeOut((p - 0.34) / 0.44);
      const popT = Math.min(1, Math.max(0, (p - 0.7) / 0.3));
      const scale = popT > 0 ? 1 + Math.sin(popT * Math.PI) * 0.085 : 1;

      ring.setAttribute('stroke-dashoffset', String(circLen * (1 - rT)));
      check.setAttribute('stroke-dashoffset', String(checkLen * (1 - cT)));
      svg.style.transform = `scale(${scale.toFixed(4)})`;

      if (popT > 0 && popT < 1) {
        pulse.setAttribute('r', String(32 + popT * 12));
        pulse.style.opacity = String((1 - popT) * 0.42);
      } else {
        pulse.style.opacity = '0';
      }

      if (p < 1) rafId = requestAnimationFrame(step);
      else rafId = null;
    };
    rafId = requestAnimationFrame(step);
  };

  return {
    play,
    destroy: () => {
      if (rafId !== null) cancelAnimationFrame(rafId);
      svg.remove();
    },
  };
}
