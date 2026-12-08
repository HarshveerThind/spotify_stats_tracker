const paths = {
  grid: (
    <>
      <rect x="3" y="3" width="7" height="7" />
      <rect x="14" y="3" width="7" height="7" />
      <rect x="3" y="14" width="7" height="7" />
      <rect x="14" y="14" width="7" height="7" />
    </>
  ),
  music: (
    <>
      <path d="M9 18V5l11-2v13M9 8l11-2" />
      <ellipse cx="6" cy="18" rx="3" ry="3" />
      <ellipse cx="17" cy="16" rx="3" ry="3" />
    </>
  ),
  wave: <path d="M3 10v4m4-8v12m5-16v20m5-16v12m4-8v4" />,
  chart: <path d="M4 3v17h17M8 14l4-5 4 3 5-7" />,
  calendar: (
    <>
      <rect x="3" y="5" width="18" height="16" />
      <path d="M3 10h18M8 3v4m8-4v4" />
    </>
  ),
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  repeat: (
    <path d="M3 9a5 5 0 0 1 5-5h12l-3-3M21 15a5 5 0 0 1-5 5H4l3 3M20 4l-3 3M4 20l3-3" />
  ),
  refresh: (
    <path d="M20 7A9 9 0 0 0 5 5L2 8m0-5v5h5M4 17a9 9 0 0 0 15 2l3-3m0 5v-5h-5" />
  ),
  sliders: (
    <>
      <path d="M4 7h4m4 0h8M4 17h10m4 0h2" />
      <circle cx="10" cy="7" r="2" />
      <circle cx="16" cy="17" r="2" />
    </>
  ),
  terminal: (
    <>
      <rect x="2" y="4" width="20" height="16" />
      <path d="m6 9 3 3-3 3m6 0h5" />
    </>
  ),
  info: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 11v6m0-11v1" />
    </>
  ),
  download: <path d="M12 3v12m-4-4 4 4 4-4M4 16v5h16v-5" />,
  logout: <path d="M9 4H4v16h5m-1-8h13m-4-4 4 4-4 4" />,
  external: <path d="M14 3h7v7m0-7-11 11M10 3H3v18h18v-7" />,
  spotify: (
    <>
      <circle cx="12" cy="12" r="10" fill="currentColor" stroke="none" />
      <path
        d="M6.5 9c4-1.3 7.5-1 11 1M7.2 12.5c3.3-1 6.5-.7 9.4.8M8 16c2.6-.7 5-.4 7.6.7"
        stroke="var(--spotify-stroke, #0b100c)"
        strokeLinecap="round"
      />
    </>
  ),
};
export default function Icon({ name, size = 20, ...props }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      {...props}
    >
      {paths[name] || paths.music}
    </svg>
  );
}
