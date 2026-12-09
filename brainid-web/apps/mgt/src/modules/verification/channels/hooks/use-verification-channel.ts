import type { ChannelSettingsView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { verificationChannelsApi } from "../../../../lib/verification-channels";

type Channel = "sms" | "email";

interface ChannelState {
  configs: Record<string, Record<string, string>>;
  data: ChannelSettingsView | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
  setConfigs: (updater: (previous: Record<string, Record<string, string>>) => Record<string, Record<string, string>>) => void;
  setData: (view: ChannelSettingsView) => void;
}

export function useVerificationChannel(channel: Channel): ChannelState {
  const [data, setData] = useState<ChannelSettingsView | null>(null);
  const [configs, setConfigs] = useState<Record<string, Record<string, string>>>({});
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    verificationChannelsApi
      .getVerificationChannelSettings({ channel })
      .then((response) => {
        if (active) {
          apply(response.data);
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

    function apply(view: ChannelSettingsView) {
      setData(view);
      const next: Record<string, Record<string, string>> = {};
      for (const provider of view.providers) {
        next[provider.provider] = { ...provider.config };
      }
      setConfigs(next);
    }

    return () => {
      active = false;
    };
  }, [channel, nonce]);

  return {
    configs,
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1),
    setConfigs,
    setData
  };
}