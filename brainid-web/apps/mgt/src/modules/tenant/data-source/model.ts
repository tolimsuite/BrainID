import type { TenantDataSourceView } from "@brainid/api-client";

export interface DataSourceForm {
  connectTimeoutMs: string;
  databaseName: string;
  host: string;
  password: string;
  poolMax: string;
  poolMin: string;
  port: string;
  schemaName: string;
  sslMode: string;
  username: string;
}

export const EMPTY_FORM: DataSourceForm = {
  host: "",
  port: "5432",
  databaseName: "",
  schemaName: "",
  username: "",
  password: "",
  sslMode: "prefer",
  poolMax: "10",
  poolMin: "1",
  connectTimeoutMs: "5000"
};

export const SSL_MODES = ["disable", "allow", "prefer", "require", "verify-ca", "verify-full"] as const;

export function formFromView(view: TenantDataSourceView): DataSourceForm {
  if (!view.configured) {
    return { ...EMPTY_FORM };
  }
  return {
    host: view.host ?? "",
    port: view.port === null || view.port === undefined ? "5432" : String(view.port),
    databaseName: view.databaseName ?? "",
    schemaName: view.schemaName ?? "",
    username: view.username ?? "",
    password: "",
    sslMode: view.sslMode ?? "prefer",
    poolMax: String(view.poolMax),
    poolMin: String(view.poolMin),
    connectTimeoutMs: String(view.connectTimeoutMs)
  };
}

export function validForm(form: DataSourceForm): boolean {
  if (form.host.trim() === "" || form.databaseName.trim() === "" || form.username.trim() === "") {
    return false;
  }
  const port = Number(form.port);
  const poolMax = Number(form.poolMax);
  const poolMin = Number(form.poolMin);
  const timeout = Number(form.connectTimeoutMs);
  return (
    Number.isInteger(port) && port >= 1 && port <= 65535 &&
    Number.isInteger(poolMax) && poolMax >= 1 && poolMax <= 50 &&
    Number.isInteger(poolMin) && poolMin >= 0 && poolMin <= poolMax &&
    Number.isInteger(timeout) && timeout >= 1000 && timeout <= 60000
  );
}

export function requestFromForm(form: DataSourceForm) {
  return {
    host: form.host.trim(),
    port: Number(form.port),
    databaseName: form.databaseName.trim(),
    schemaName: form.schemaName.trim() === "" ? undefined : form.schemaName.trim(),
    username: form.username.trim(),
    password: form.password.trim() === "" ? undefined : form.password.trim(),
    sslMode: form.sslMode,
    poolMax: Number(form.poolMax),
    poolMin: Number(form.poolMin),
    connectTimeoutMs: Number(form.connectTimeoutMs)
  };
}