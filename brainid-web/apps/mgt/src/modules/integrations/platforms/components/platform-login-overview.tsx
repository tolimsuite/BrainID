import { LockPasswordIcon, UserIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { i18n } from "../../../../i18n";
import { dingtalkLogo, feishuLogo } from "../../../../lib/assets";
import { integrationsApi } from "../../../../lib/integrations";

const PROVIDERS = [
  { key: "feishu", logo: feishuLogo },
  { key: "dingtalk", logo: dingtalkLogo }
] as const;

type ProviderKey = (typeof PROVIDERS)[number]["key"];

export function PlatformLoginOverview() {
  const [enabled, setEnabled] = useState<ProviderKey[]>([]);
  const [order, setOrder] = useState<ProviderKey[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [busy, setBusy] = useState(false);
  const [dragging, setDragging] = useState<ProviderKey | null>(null);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    integrationsApi
      .getPlatformLoginSettings()
      .then((response) => {
        if (active) {
          setEnabled(response.data.enabledProviders as ProviderKey[]);
          setOrder(response.data.providerOrder as ProviderKey[]);
          setError(false);
        }
      })
      .catch(() => {
        if (active) {
          setError(true);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [nonce]);

  function toggle(key: ProviderKey) {
    setEnabled((previous) =>
      previous.includes(key)
        ? previous.filter((item) => item !== key)
        : [...previous, key]
    );
  }

  function move(source: ProviderKey, target: ProviderKey) {
    if (source === target) {
      return;
    }
    setOrder((previous) => {
      const next = previous.filter((item) => item !== source);
      const index = next.indexOf(target);
      next.splice(index < 0 ? next.length : index, 0, source);
      return next;
    });
  }

  async function save() {
    setBusy(true);
    try {
      await integrationsApi.updatePlatformLoginSettings({
        platformLoginSettingsUpdateRequest: {
          enabledProviders: enabled,
          providerOrder: order
        }
      });
      toast.success(i18n.t("console.thirdParty.saved"));
      setNonce((value) => value + 1);
    } catch {
      toast.error(i18n.t("console.thirdParty.saveFailed"));
    } finally {
      setBusy(false);
    }
  }

  if (error) {
    return (
      <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
        <p className="text-sm text-muted-foreground">
          {i18n.t("console.thirdParty.overview.error")}
        </p>
        <Button size="sm" type="button" variant="outline" onClick={() => setNonce((value) => value + 1)}>
          {i18n.t("console.thirdParty.overview.retry")}
        </Button>
      </div>
    );
  }

  const enabledOrdered = order
    .filter((key) => enabled.includes(key))
    .map((key) => PROVIDERS.find((provider) => provider.key === key))
    .filter((provider): provider is (typeof PROVIDERS)[number] => provider !== undefined);

  return (
    <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
      <div className="m-4 flex items-start gap-4 rounded-lg border border-border bg-muted/30 p-4">
        <div className="grid size-11 shrink-0 grid-cols-2 gap-0.5 rounded-md bg-primary p-1.5">
          {Array.from({ length: 4 }, (_, index) => (
            <span className="rounded-[2px] bg-primary-foreground" key={index} />
          ))}
        </div>
        <div className="min-w-0">
          <h3 className="text-base font-semibold">
            {i18n.t("console.thirdParty.overview.title")}
          </h3>
          <p className="mt-1 text-sm leading-6 text-muted-foreground">
            {i18n.t("console.thirdParty.overview.description")}
          </p>
        </div>
      </div>

      <div className="px-6 pb-6">
        <div className="grid grid-cols-1 gap-x-4 gap-y-4 md:grid-cols-[150px_1fr]">
          <div className="pt-2 text-sm text-muted-foreground md:text-right">
            {i18n.t("console.thirdParty.overview.platformSwitches")}
          </div>
          <div className="flex flex-wrap items-center gap-6">
            {PROVIDERS.map((provider) => (
              <label className="flex items-center gap-2 text-sm" key={provider.key}>
                <input
                  checked={enabled.includes(provider.key)}
                  className="size-4 accent-primary"
                  type="checkbox"
                  onChange={() => toggle(provider.key)}
                />
                <img alt="" className="size-4" src={provider.logo} />
                {i18n.t(`console.thirdParty.tabs.${provider.key}`)}
              </label>
            ))}
          </div>
          <div className="pt-2 text-sm text-muted-foreground md:text-right">
            {i18n.t("console.thirdParty.overview.previewOrder")}
          </div>
          <div className="hidden md:block" />
        </div>

        <div className="mt-3 flex justify-center">
          <div className="w-full max-w-md rounded-2xl bg-card p-5 shadow-sm ring-1 ring-border/50">
            <div className="grid grid-cols-[minmax(0,5fr)_minmax(0,7fr)] gap-4">
              <div className="flex flex-col items-center gap-2.5">
                <p className="text-center text-xs font-medium">
                  <span className="text-primary">{i18n.t("login.feishu.app")}</span>
                  <span className="text-foreground">{i18n.t("login.feishu.scanSuffix")}</span>
                </p>
                <div className="w-full max-w-24 rounded-lg bg-card p-1.5 shadow-md ring-1 ring-border/60">
                  <MiniQr className="w-full" />
                </div>
                <div className="text-center">
                  <p className="text-[11px] text-muted-foreground">
                    {i18n.t("login.otherMethods")}
                  </p>
                  <div className="mt-2 flex min-h-8 items-center justify-center gap-2">
                    {enabledOrdered.length === 0 ? (
                      <span className="text-[11px] text-muted-foreground">—</span>
                    ) : (
                      enabledOrdered.map((provider) => (
                        <button
                          aria-label={i18n.t(`console.thirdParty.tabs.${provider.key}`)}
                          className="flex size-8 cursor-grab items-center justify-center rounded-full bg-card ring-1 ring-border/60 transition-colors outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring/50 active:cursor-grabbing"
                          draggable
                          key={provider.key}
                          type="button"
                          onDragStart={() => setDragging(provider.key)}
                          onDragOver={(event) => event.preventDefault()}
                          onDrop={() => {
                            if (dragging) {
                              move(dragging, provider.key);
                            }
                            setDragging(null);
                          }}
                        >
                          <img alt="" className="size-5" src={provider.logo} />
                        </button>
                      ))
                    )}
                  </div>
                </div>
              </div>
              <div className="border-l border-border pl-4">
                <div className="flex items-center gap-3 text-sm">
                  <span className="text-muted-foreground">{i18n.t("login.tabs.phone")}</span>
                  <span className="font-semibold text-foreground">{i18n.t("login.tabs.account")}</span>
                </div>
                <div className="mt-3 flex flex-col gap-2">
                  <div className="flex h-9 items-center gap-2 rounded-lg border border-input bg-transparent px-2.5 text-xs text-muted-foreground">
                    <HugeiconsIcon icon={UserIcon} size={14} strokeWidth={1.7} />
                    <span className="truncate">{i18n.t("login.accountPlaceholder")}</span>
                  </div>
                  <div className="flex h-9 items-center gap-2 rounded-lg border border-input bg-transparent px-2.5 text-xs text-muted-foreground">
                    <HugeiconsIcon icon={LockPasswordIcon} size={14} strokeWidth={1.7} />
                    <span className="truncate">{i18n.t("login.passwordPlaceholder")}</span>
                  </div>
                </div>
                <div className="mt-3 flex h-9 items-center justify-center rounded-lg bg-primary text-sm font-semibold text-primary-foreground">
                  {i18n.t("login.submit")}
                </div>
                <div className="mt-2 flex items-center justify-between text-[11px]">
                  <span className="text-primary">{i18n.t("login.forgot")}</span>
                  <span className="text-muted-foreground">{i18n.t("login.emailCode")}</span>
                </div>
              </div>
            </div>
            <p className="mt-3 border-t border-border pt-2.5 text-center text-[11px] text-muted-foreground">
              {i18n.t("console.thirdParty.overview.dragHint")}
            </p>
          </div>
        </div>

        <div className="mt-4 flex justify-end">
          <Button disabled={busy} size="sm" type="button" onClick={() => void save()}>
            {i18n.t("console.thirdParty.save")}
          </Button>
        </div>
      </div>
    </div>
  );
}

function MiniQr({ className }: Readonly<{ className?: string }>) {
  const size = 21;
  const dots: { column: number; row: number }[] = [];
  for (let row = 0; row < size; row += 1) {
    for (let column = 0; column < size; column += 1) {
      const inFinder =
        (row < 5 && column < 5) ||
        (row < 5 && column >= size - 5) ||
        (row >= size - 5 && column < 5);
      if (!inFinder && (row * 7 + column * 11 + row * column) % 5 < 2) {
        dots.push({ column, row });
      }
    }
  }
  return (
    <svg
      aria-label={i18n.t("login.feishu.qrLabel")}
      className={className}
      role="img"
      shapeRendering="crispEdges"
      viewBox={`0 0 ${size} ${size}`}
    >
      <rect fill="#ffffff" height={size} width={size} />
      {[[0, 0], [size - 5, 0], [0, size - 5]].map(([x, y]) => (
        <g key={`${x}-${y}`}>
          <rect fill="#0a0a0a" height={5} width={5} x={x} y={y} />
          <rect fill="#ffffff" height={3} width={3} x={x + 1} y={y + 1} />
          <rect fill="#0a0a0a" height={1} width={1} x={x + 2} y={y + 2} />
        </g>
      ))}
      {dots.map((dot) => (
        <rect
          fill="#0a0a0a"
          height={1}
          key={`${dot.column}-${dot.row}`}
          width={1}
          x={dot.column}
          y={dot.row}
        />
      ))}
    </svg>
  );
}
