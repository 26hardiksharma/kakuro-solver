/** Minimal chalk-line illustration echoing a quiet midnight puzzle desk. */
export function HearthSketch() {
  return (
    <svg
      className="hearth-sketch"
      viewBox="0 0 320 190"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
    >
      {/* Desk baseline & soft chalk hatching */}
      <path d="M12 152 H308" stroke="#f2e7d3" strokeWidth="1.8" strokeLinecap="round" opacity="0.88" />
      <path d="M36 161 H284" stroke="#f2e7d3" strokeWidth="0.8" strokeLinecap="round" strokeDasharray="3 5" opacity="0.32" />
      <path d="M68 168 H248" stroke="#f2e7d3" strokeWidth="0.7" strokeLinecap="round" strokeDasharray="2 7" opacity="0.22" />
      <path d="M110 175 H210" stroke="#f2e7d3" strokeWidth="0.6" strokeLinecap="round" strokeDasharray="1 6" opacity="0.16" />

      {/* Open Kakuro notebook */}
      <g stroke="#f2e7d3" strokeLinecap="round" strokeLinejoin="round">
        {/* Back cover */}
        <path d="M54 148 L72 94 L164 88 L178 148 Z" strokeWidth="1.5" opacity="0.78" />
        {/* Inner grid sketch */}
        <path d="M82 104 L152 99" strokeWidth="1" opacity="0.55" />
        <path d="M77 119 L157 114" strokeWidth="1" opacity="0.55" />
        <path d="M72 134 L162 129" strokeWidth="1" opacity="0.55" />
        <path d="M104 102 L97 146" strokeWidth="1" opacity="0.55" />
        <path d="M129 101 L126 146" strokeWidth="1" opacity="0.55" />
        {/* Clue diagonal slashes */}
        <path d="M82 104 L99 117" strokeWidth="1" opacity="0.7" />
        <path d="M104 102 L127 116" strokeWidth="1" opacity="0.7" />
        {/* Pencil resting diagonally */}
        <path d="M144 150 L178 106" strokeWidth="1.7" opacity="0.88" />
        <path d="M178 106 L181 101 L175 104" strokeWidth="1.2" opacity="0.88" />
        {/* Hand-written digit hints */}
        <text x="108" y="131" fill="#ecd078" fontSize="11" fontFamily="Fraunces, serif" fontWeight="700" opacity="0.9">
          7
        </text>
        <text x="135" y="128" fill="#f2e7d3" fontSize="10" fontFamily="Fraunces, serif" fontWeight="600" opacity="0.75">
          4
        </text>
      </g>

      {/* Steaming teacup */}
      <g stroke="#f2e7d3" strokeLinecap="round" strokeLinejoin="round">
        <path d="M244 134 H268 L265 151 H247 Z" strokeWidth="1.4" opacity="0.78" />
        <path d="M267 137 C276 137 275 147 266 147" strokeWidth="1.2" opacity="0.72" />
        <path d="M251 127 C248 121 255 118 252 112" strokeWidth="1" opacity="0.45" />
        <path d="M260 126 C257 120 264 117 261 110" strokeWidth="1" opacity="0.38" />
      </g>

      {/* Small brass candle holder & glowing flame */}
      <g>
        {/* Warm glow halo */}
        <circle cx="212" cy="128" r="28" fill="#ecd078" opacity="0.08" />
        <circle cx="212" cy="128" r="15" fill="#ecd078" opacity="0.11" />
        {/* Candle body & saucer */}
        <path d="M204 136 H220 V149 H204 Z" stroke="#f2e7d3" strokeWidth="1.4" strokeLinejoin="round" opacity="0.88" />
        <path d="M196 149 H228" stroke="#f2e7d3" strokeWidth="1.6" strokeLinecap="round" opacity="0.88" />
        {/* Wick */}
        <path d="M212 136 V132" stroke="#f2e7d3" strokeWidth="1.2" strokeLinecap="round" opacity="0.9" />
        {/* Flame */}
        <path
          className="flame-outer"
          d="M212 111 C219 120 220 128 212 133 C204 128 205 120 212 111 Z"
          fill="#ecd078"
          opacity="0.95"
        />
        <path
          className="flame-inner"
          d="M212 120 C215 124 216 129 212 132 C208 129 209 124 212 120 Z"
          fill="#fbf4de"
          opacity="0.95"
        />
      </g>

      {/* Crescent moon & quiet stars above */}
      <path
        d="M114 34 A14 14 0 1 0 129 53 A11 11 0 1 1 114 34 Z"
        stroke="#f2e7d3"
        strokeWidth="1.2"
        fill="rgba(242,231,211,0.12)"
        opacity="0.8"
      />
      <circle cx="80" cy="48" r="1.3" fill="#f2e7d3" opacity="0.55" />
      <circle cx="152" cy="30" r="1.1" fill="#ecd078" opacity="0.65" />
      <circle cx="192" cy="46" r="1.4" fill="#f2e7d3" opacity="0.45" />
      <circle cx="242" cy="36" r="1.1" fill="#f2e7d3" opacity="0.5" />
      <circle cx="272" cy="64" r="1.2" fill="#ecd078" opacity="0.4" />
    </svg>
  );
}
