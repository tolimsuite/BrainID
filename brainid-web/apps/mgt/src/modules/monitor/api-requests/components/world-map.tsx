import { i18n } from "../../../../i18n";
import { countryLabel, worldMap } from "../geo/map-data";
import type { LonLat } from "../geo/map-data";
import { bucketColor } from "../model";
import type { MapBucket } from "../model";

interface WorldMapProps {
  buckets: MapBucket[];
  max: number;
  values: Map<string, number>;
}

const PADDING = 8;
const WIDTH = 980;
const [MIN_LON, MIN_LAT, MAX_LON, MAX_LAT] = boundsOf();
const SCALE = (WIDTH - PADDING * 2) / (MAX_LON - MIN_LON);
const HEIGHT = Math.round((MAX_LAT - MIN_LAT) * SCALE + PADDING * 2);

function boundsOf(): [number, number, number, number] {
  let minLon = Number.POSITIVE_INFINITY;
  let minLat = Number.POSITIVE_INFINITY;
  let maxLon = Number.NEGATIVE_INFINITY;
  let maxLat = Number.NEGATIVE_INFINITY;
  for (const country of worldMap.countries) {
    for (const ring of country.rings) {
      for (const [lon, lat] of ring) {
        minLon = Math.min(minLon, lon);
        minLat = Math.min(minLat, lat);
        maxLon = Math.max(maxLon, lon);
        maxLat = Math.max(maxLat, lat);
      }
    }
  }
  return [minLon, minLat, maxLon, maxLat];
}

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

export function WorldMap({ buckets, max, values }: Readonly<WorldMapProps>) {
  return (
    <svg
      aria-label={i18n.t("console.apiRequests.map.ariaLabel")}
      className="block h-auto w-full"
      role="img"
      viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
    >
      {worldMap.countries.map((country) => {
        const value = values.get(country.name) ?? 0;
        return (
          <path
            d={ringsPath(country.rings)}
            fill={bucketColor(value, max, buckets)}
            key={country.name}
            stroke="var(--card)"
            strokeLinejoin="round"
            strokeWidth="0.6"
          >
            <title>{`${countryLabel(country.name, i18n.locale)}: ${i18n.formatNumber(value)}`}</title>
          </path>
        );
      })}
    </svg>
  );
}