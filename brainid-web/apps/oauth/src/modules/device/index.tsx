import { useLocale } from "../../hooks/use-locale";
import { DeviceForm } from "./components/device-form";
import { useDeviceCode } from "./hooks/use-device-code";

export function DevicePage() {
  useLocale();
  const { code, setCode, submit } = useDeviceCode();

  return <DeviceForm code={code} onChange={setCode} onSubmit={submit} />;
}