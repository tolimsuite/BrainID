import { i18n } from "../../../../i18n";
import { chinaMap } from "../geo/map-data";
import type { LonLat } from "../geo/map-data";
import { bucketColor } from "../model";
import type { MapBucket } from "../model";

interface ChinaMapProps {
  buckets: MapBucket[];
  max: number;
  values: Map<string, number>;
}

const [MIN_LON, MIN_LAT, MAX_LON, MAX_LAT] = chinaMap.bounds;
const WIDTH = 760;
const PADDING = 10;
const SCALE = (WIDTH - PADDING * 2) / (MAX_LON - MIN_LON);
const HEIGHT = Math.round((MAX_LAT - MIN_LAT) * SCALE + PADDING * 2);

const SOUTH_SEA_WIDTH = 78;
const SOUTH_SEA_HEIGHT = 104;
const SOUTH_SEA_X = WIDTH - SOUTH_SEA_WIDTH - 10;
const SOUTH_SEA_Y = HEIGHT - SOUTH_SEA_HEIGHT - 28;
const southSeaBounds = ringBounds(chinaMap.southSea);

function project(lon: number, lat: number): [number, number] {
  return [PADDING + (lon - MIN_LON) * SCALE, PADDING + (MAX_LAT - lat) * SCALE];
}

function ringsPath(rings: LonLat[][]): string {
  return rings
    .map((ring) =>
      ring
        .map(([lon, lat], index) => {
          const [x, y] = project(lon, lat);
          return `${index === 0 ? "M" : "L"}${x.toFixed(1)},${y.toFixed(1)}`;
        })
        .join(" ")
    )
    .map((path) => (path ? `${path} Z` : path))
    .join(" ");
}

function ringBounds(rings: LonLat[][]): [number, number, number, number] {
  let minLon = Number.POSITIVE_INFINITY;
  let minLat = Number.POSITIVE_INFINITY;
  let maxLon = Number.NEGATIVE_INFINITY;
  let maxLat = Number.NEGATIVE_INFINITY;
  for (const ring of rings) {
    for (const [lon, lat] of ring) {
      minLon = Math.min(minLon, lon);
      minLat = Math.min(minLat, lat);
      maxLon = Math.max(maxLon, lon);
      maxLat = Math.max(maxLat, lat);
    }
  }
  return [minLon, minLat, maxLon, maxLat];
}

function southSeaPath(): { path: string; scale: number; x: number; y: number } {
  const [minLon, minLat, maxLon, maxLat] = southSeaBounds;
  const scale = Math.min(
    (SOUTH_SEA_WIDTH - 10) / (maxLon - minLon),
    (SOUTH_SEA_HEIGHT - 10) / (maxLat - minLat)
  );
  const offsetX = SOUTH_SEA_X + (SOUTH_SEA_WIDTH - (maxLon - minLon) * scale) / 2;
  const offsetY = SOUTH_SEA_Y + (SOUTH_SEA_HEIGHT - (maxLat - minLat) * scale) / 2;
  const path = chinaMap.southSea
    .map((ring) =>
      ring
        .map(([lon, lat], index) => {
          const x = offsetX + (lon - minLon) * scale;
          const y = offsetY + (maxLat - lat) * scale;
          return `${index === 0 ? "M" : "L"}${x.toFixed(1)},${y.toFixed(1)}`;
        })
        .join(" ")
    )
    .map((segment) => `${segment} Z`)
    .join(" ");
  return { path, scale, x: offsetX, y: offsetY };
}

const southSea = southSeaPath();

export function ChinaMap({ buckets, max, values }: Readonly<ChinaMapProps>) {
  return (
    <svg
      aria-label={i18n.t("console.apiRequests.map.ariaLabel")}
      className="block h-auto w-full"
      role="img"
      viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
    >
      {chinaMap.provinces.map((province) => {
        const value = values.get(province.short) ?? 0;
        return (
          <path
            d={ringsPath(province.rings)}
            fill={bucketColor(value, max, buckets)}
            key={province.name}
            stroke="var(--card)"
            strokeLinejoin="round"
            strokeWidth="0.7"
          >
            <title>{`${province.short}: ${i18n.formatNumber(value)}`}</title>
          </path>
        );
      })}
      {chinaMap.provinces.map((province) => {
        const [x, y] = project(province.center[0], province.center[1]);
        return (
          <text
            fill="var(--muted-foreground)"
            fontSize="10"
            key={`label-${province.name}`}
            paintOrder="stroke"
            pointerEvents="none"
            stroke="var(--card)"
            strokeLinejoin="round"
            strokeWidth="2.5"
            textAnchor="middle"
            x={x}
            y={y}
          >
            {province.short}
          </text>
        );
      })}
      <g>
        <rect
          fill="var(--card)"
          height={SOUTH_SEA_HEIGHT}
          rx="3"
          stroke="var(--border)"
          strokeWidth="1"
          width={SOUTH_SEA_WIDTH}
          x={SOUTH_SEA_X}
          y={SOUTH_SEA_Y}
        />
        <path d={southSea.path} fill="none" stroke="var(--muted-foreground)" strokeWidth="1.2">
          <title>{i18n.t("console.apiRequests.map.southSea")}</title>
        </path>
        <text
          fill="var(--muted-foreground)"
          fontSize="9"
          textAnchor="middle"
          x={SOUTH_SEA_X + SOUTH_SEA_WIDTH / 2}
          y={SOUTH_SEA_Y + SOUTH_SEA_HEIGHT + 12}
        >
          {i18n.t("console.apiRequests.map.southSea")}
        </text>
      </g>
    </svg>
  );
}