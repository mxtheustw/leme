// Roda do leme estilizada
export function Logo({ size = 30 }: { size?: number }) {
  const spokes = Array.from({ length: 8 }, (_, i) => (i * Math.PI) / 4);
  return (
    <span className="logo" style={{ width: size, height: size }} aria-hidden>
      <svg viewBox="0 0 24 24" width={size * 0.78} height={size * 0.78} fill="none" stroke="#fff" strokeLinecap="round">
        {spokes.map((a) => (
          <line key={a} x1={12 + Math.cos(a) * 2.6} y1={12 + Math.sin(a) * 2.6} x2={12 + Math.cos(a) * 11} y2={12 + Math.sin(a) * 11} strokeWidth="1.8" />
        ))}
        <circle cx="12" cy="12" r="7" strokeWidth="2" />
        <circle cx="12" cy="12" r="2.6" strokeWidth="1.8" />
      </svg>
    </span>
  );
}
