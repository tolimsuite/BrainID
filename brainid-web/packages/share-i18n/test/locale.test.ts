import { afterEach, describe, expect, it, vi } from "vitest";

import {
  detectSystemLocale,
  persistLocale,
  resolveInitialLocale
} from "../src/locale";

const SUPPORTED = ["en-US", "zh-CN"];

function stubLanguages(languages: string[], language = languages[0] ?? "") {
  vi.stubGlobal("navigator", { languages, language });
}

function stubStorage() {
  const store = new Map<string, string>();
  vi.stubGlobal("window", {
    localStorage: {
      getItem: (key: string) => store.get(key) ?? null,
      setItem: (key: string, value: string) => {
        store.set(key, value);
      },
      removeItem: (key: string) => {
        store.delete(key);
      }
    }
  });
}

describe("detectSystemLocale", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("matches a supported locale exactly", () => {
    stubLanguages(["en-US"]);

    expect(detectSystemLocale(SUPPORTED, "zh-CN")).toBe("en-US");
  });

  it("matches by primary language subtag", () => {
    stubLanguages(["zh-TW"]);

    expect(detectSystemLocale(SUPPORTED, "en-US")).toBe("zh-CN");
  });

  it("falls back when no system locale is supported", () => {
    stubLanguages(["ja-JP", "ko-KR"]);

    expect(detectSystemLocale(SUPPORTED, "en-US")).toBe("en-US");
  });

  it("uses the first supported language in preference order", () => {
    stubLanguages(["ja-JP", "zh-HK", "en-GB"]);

    expect(detectSystemLocale(SUPPORTED, "en-US")).toBe("zh-CN");
  });

  it("falls back when navigator is unavailable", () => {
    vi.stubGlobal("navigator", undefined);

    expect(detectSystemLocale(SUPPORTED, "en-US")).toBe("en-US");
  });
});

describe("resolveInitialLocale", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("prefers the stored locale over the system locale", () => {
    stubStorage();
    stubLanguages(["en-US"]);
    persistLocale("zh-CN");

    expect(resolveInitialLocale(SUPPORTED, "en-US")).toBe("zh-CN");
  });

  it("ignores an unsupported stored locale and detects the system locale", () => {
    stubStorage();
    stubLanguages(["zh-CN"]);
    persistLocale("fr-FR");

    expect(resolveInitialLocale(SUPPORTED, "en-US")).toBe("zh-CN");
  });
});