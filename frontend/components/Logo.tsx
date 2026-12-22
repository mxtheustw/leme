// Roda do leme estilizada sobre o gradiente da marca
export function Logo({ size = 34 }: { size?: number }) {
  const spokes = Array.from({ length: 8 }, (_, i) => (i * Math.PI) / 4);
  return (
    <span className="logo" style={{ width: size, height: size }} aria-hidden>
      <svg viewBox="0 0 24 24" width={size * 0.7} height={size * 0.7} fill="none" stroke="#03241b" strokeLinecap="round">
        {spokes.map((a) => (
          <line key={a} x1={12 + Math.cos(a) * 2.6} y1={12 + Math.sin(a) * 2.6} x2={12 + Math.cos(a) * 11} y2={12 + Math.sin(a) * 11} strokeWidth="1.9" />
        ))}
        <circle cx="12" cy="12" r="7" strokeWidth="2.1" />
        <circle cx="12" cy="12" r="2.6" strokeWidth="1.9" />
      </svg>
    </span>
  );
}
