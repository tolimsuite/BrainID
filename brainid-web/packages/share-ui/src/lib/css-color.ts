const OKLCH_PATTERN =
  /^oklch\(\s*([0-9]*\.?[0-9]+)\s+([0-9]*\.?[0-9]+)\s+(-?[0-9]*\.?[0-9]+)(?:deg)?\s*(?:\/\s*([0-9]*\.?[0-9]+)(%?))?\s*\)$/i;

function clamp(value: number, min: number, max: number) {
  return Math.min(max, Math.max(min, value));
}

function linearToSrgb(value: number) {
  return value <= 0.0031308 ? 12.92 * value : 1.055 * Math.pow(value, 1 / 2.4) - 0.055;
}

function oklchToRgb(lightness: number, chroma: number, hue: number): [number, number, number] {
  const radians = (hue * Math.PI) / 180;
  const a = chroma * Math.cos(radians);
  const b = chroma * Math.sin(radians);

  const l = Math.pow(lightness + 0.3963377774 * a + 0.2158037573 * b, 3);
  const m = Math.pow(lightness - 0.1055613458 * a - 0.0638541728 * b, 3);
  const s = Math.pow(lightness - 0.0894841775 * a - 1.291485548 * b, 3);

  const red = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
  const green = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
  const blue = -0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s;

  return [red, green, blue].map((channel) =>
    Math.round(clamp(linearToSrgb(channel), 0, 1) * 255)
  ) as [number, number, number];
}

export function toEChartsColor(value: string): string {
  const color = value.trim();

  if (!/^oklch\(/i.test(color)) {
    return color;
  }

  const match = OKLCH_PATTERN.exec(color);
  if (!match) {
    throw new Error(`Unsupported oklch color: ${value}`);
  }

  const [red, green, blue] = oklchToRgb(Number(match[1]), Number(match[2]), Number(match[3]));
  const alpha = match[4] === undefined ? 1 : Number(match[4]) / (match[5] === '%' ? 100 : 1);

  return alpha >= 1
    ? `rgb(${red}, ${green}, ${blue})`
    : `rgba(${red}, ${green}, ${blue}, ${clamp(alpha, 0, 1)})`;
}
