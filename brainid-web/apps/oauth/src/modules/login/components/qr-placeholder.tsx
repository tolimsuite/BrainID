import { i18n } from "../../../i18n";

const MODULE_COUNT = 29;
const QUIET_ZONE = 2;
const VIEW_SIZE = MODULE_COUNT + QUIET_ZONE * 2;
const FINDER_SIZE = 7;
const ALIGNMENT_CENTER = 22;

function createRandom(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let value = state;
    value = Math.imul(value ^ (value >>> 15), value | 1);
    value ^= value + Math.imul(value ^ (value >>> 7), value | 61);
    return ((value ^ (value >>> 14)) >>> 0) / 4294967296;
  };
}

function finderOrigin(row: number, column: number) {
  const last = MODULE_COUNT - FINDER_SIZE;
  if (row < FINDER_SIZE && column < FINDER_SIZE) {
    return { row: 0, column: 0 };
  }
  if (row < FINDER_SIZE && column >= last) {
    return { row: 0, column: last };
  }
  if (row >= last && column < FINDER_SIZE) {
    return { row: last, column: 0 };
  }
  return null;
}

function buildModules(): boolean[][] {
  const random = createRandom(0xb4a1d);
  const modules = Array.from({ length: MODULE_COUNT }, () =>
    new Array<boolean>(MODULE_COUNT).fill(false)
  );

  for (let row = 0; row < MODULE_COUNT; row += 1) {
    for (let column = 0; column < MODULE_COUNT; column += 1) {
      const origin = finderOrigin(row, column);
      if (origin) {
        const ring = Math.max(Math.abs(row - origin.row - 3), Math.abs(column - origin.column - 3));
        modules[row][column] = ring === 3 || ring <= 1;
        continue;
      }
      const alignmentRing = Math.max(
        Math.abs(row - ALIGNMENT_CENTER),
        Math.abs(column - ALIGNMENT_CENTER)
      );
      if (alignmentRing <= 2) {
        modules[row][column] = alignmentRing !== 1;
        continue;
      }
      if (row === 6 || column === 6) {
        modules[row][column] = (row + column) % 2 === 0;
        continue;
      }
      modules[row][column] = random() < 0.46;
    }
  }

  return modules;
}

const modules = buildModules();

export function QrPlaceholder({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-label={i18n.t("login.feishu.qrLabel")}
      className={className}
      role="img"
      shapeRendering="crispEdges"
      viewBox={`0 0 ${VIEW_SIZE} ${VIEW_SIZE}`}
    >
      {/* QR codes must stay dark-on-light regardless of theme. */}
      <rect fill="#ffffff" height={VIEW_SIZE} width={VIEW_SIZE} />
      {modules.flatMap((rowModules, row) =>
        rowModules.map((filled, column) =>
          filled ? (
            <rect
              fill="#0a0a0a"
              height={1}
              key={`${row}-${column}`}
              width={1}
              x={column + QUIET_ZONE}
              y={row + QUIET_ZONE}
            />
          ) : null
        )
      )}
    </svg>
  );
}