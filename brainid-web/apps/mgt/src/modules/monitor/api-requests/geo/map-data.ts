import chinaData from "./china-provinces.json";
import worldData from "./world-countries.json";

export type LonLat = [number, number];

export interface ChinaProvince {
  center: LonLat;
  name: string;
  rings: LonLat[][];
  short: string;
}

export interface WorldCountry {
  iso: string;
  name: string;
  nameZh: string;
  rings: LonLat[][];
}

interface RawChinaProvince {
  c: LonLat;
  n: string;
  r: LonLat[][];
  s: string;
}

interface RawWorldCountry {
  i: string;
  n: string;
  r: LonLat[][];
  z: string;
}

interface ChinaMapSource {
  bounds: [number, number, number, number];
  provinces: RawChinaProvince[];
  southSea: LonLat[][];
}

interface WorldMapSource {
  countries: RawWorldCountry[];
}

const chinaSource = chinaData as unknown as ChinaMapSource;
const worldSource = worldData as unknown as WorldMapSource;

export const chinaMap = {
  bounds: chinaSource.bounds,
  provinces: chinaSource.provinces.map((province) => ({
    center: province.c,
    name: province.n,
    rings: province.r,
    short: province.s
  })) satisfies ChinaProvince[],
  southSea: chinaSource.southSea
};

export const worldMap = {
  countries: worldSource.countries.map((country) => ({
    iso: country.i,
    name: country.n,
    nameZh: country.z,
    rings: country.r
  })) satisfies WorldCountry[]
};

const COUNTRY_ALIASES: Record<string, string> = {
  "中国": "china",
  burma: "myanmar",
  "central african republic": "central african rep.",
  "czech republic": "czechia",
  "democratic republic of the congo": "dem. rep. congo",
  "dominican republic": "dominican rep.",
  "east timor": "timor-leste",
  "equatorial guinea": "eq. guinea",
  "ivory coast": "côte d'ivoire",
  macedonia: "north macedonia",
  "republic of the congo": "congo",
  "solomon islands": "solomon is.",
  "south sudan": "s. sudan",
  swaziland: "eswatini",
  "united states": "united states of america",
  "western sahara": "w. sahara"
};

const COUNTRY_ZH_SHORT: Record<string, string> = {
  china: "中国",
  "south korea": "韩国",
  "north korea": "朝鲜",
  "united states of america": "美国",
  "united kingdom": "英国",
  "united arab emirates": "阿联酋",
  "bosnia and herz.": "波黑",
  "central african rep.": "中非",
  "dem. rep. congo": "刚果（金）",
  congo: "刚果（布）",
  "dominican rep.": "多米尼加",
  "eq. guinea": "赤道几内亚",
  "s. sudan": "南苏丹",
  "solomon is.": "所罗门群岛",
  "w. sahara": "西撒哈拉",
  "falkland is.": "福克兰群岛",
  "fr. s. antarctic lands": "法属南部领地",
  "côte d'ivoire": "科特迪瓦",
  eswatini: "斯威士兰",
  "timor-leste": "东帝汶",
  "n. cyprus": "北塞浦路斯"
};

const COUNTRY_ZH_FALLBACK: Record<string, string> = {
  singapore: "新加坡",
  "hong kong": "香港",
  macao: "澳门",
  malta: "马耳他",
  bahrain: "巴林",
  mauritius: "毛里求斯",
  cyprus: "塞浦路斯",
  iceland: "冰岛"
};

const countryIndex = new Map<string, WorldCountry>();
for (const country of worldMap.countries) {
  for (const key of [country.name, country.nameZh, country.iso]) {
    if (key) {
      countryIndex.set(key.toLowerCase(), country);
    }
  }
}

export function findCountry(name: string): WorldCountry | undefined {
  const key = name.trim().toLowerCase();
  return countryIndex.get(key) ?? countryIndex.get(COUNTRY_ALIASES[key] ?? "");
}

export function countryLabel(name: string, locale: string): string {
  const country = findCountry(name);
  if (!locale.startsWith("zh")) {
    return country?.name ?? name;
  }
  if (country) {
    return COUNTRY_ZH_SHORT[country.name.toLowerCase()] ?? (country.nameZh || country.name);
  }
  return COUNTRY_ZH_FALLBACK[name.trim().toLowerCase()] ?? name;
}