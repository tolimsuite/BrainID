import { Add01Icon, Delete02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Textarea,
  ToggleGroup,
  ToggleGroupItem,
  toast
} from "@brainid/share-ui";
import { useEffect, useId, useRef, useState } from "react";

import { RowAction } from "../../../components/row-action";
import { i18n } from "../../../i18n";
import { appsApi } from "../../../lib/applications";
import { useApplicationDetail } from "../hooks/use-application-detail";

const LOGO_MAX_BYTES = 300 * 1024;

function randomSecret(): string {
  const bytes = new Uint8Array(24);
  crypto.getRandomValues(bytes);
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

function failureMessage(failure: unknown): string {
  const data = (failure as { response?: { data?: { detail?: string } } }).response?.data;
  return data?.detail ?? i18n.t("console.applications.form.failed");
}

export function ApplicationFormDialog({
  applicationId,
  mode,
  onOpenChange,
  onSaved,
  open
}: Readonly<{
  applicationId: string | null;
  mode: "create" | "edit";
  onOpenChange: (open: boolean) => void;
  onSaved: () => void;
  open: boolean;
}>) {
  const clientIdInputId = useId();
  const nameId = useId();
  const introId = useId();
  const secretId = useId();
  const homeUrlId = useId();
  const oneKeyId = useId();
  const pushUrlId = useId();
  const logoInputRef = useRef<HTMLInputElement>(null);
  const { detail, loading } = useApplicationDetail(open && mode === "edit" ? applicationId : null);

  const [clientId, setClientId] = useState("");
  const [name, setName] = useState("");
  const [logo, setLogo] = useState<string | null>(null);
  const [intro, setIntro] = useState("");
  const [secret, setSecret] = useState("");
  const [homeUrl, setHomeUrl] = useState("");
  const [oneKeyLoginUrl, setOneKeyLoginUrl] = useState("");
  const [redirectUris, setRedirectUris] = useState<string[]>([""]);
  const [status, setStatus] = useState<"active" | "disabled">("active");
  const [isPublic, setIsPublic] = useState(true);
  const [receivePush, setReceivePush] = useState(false);
  const [pushUrl, setPushUrl] = useState("");
  const [pushLogout, setPushLogout] = useState(false);
  const [directTicket, setDirectTicket] = useState(false);
  const [proxyCaptcha, setProxyCaptcha] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) {
      return;
    }
    if (detail !== null) {
      setClientId(detail.clientId);
      setName(detail.name);
      setLogo(detail.logo ?? null);
      setIntro(detail.intro ?? "");
      setSecret("");
      setHomeUrl(detail.homeUrl ?? "");
      setOneKeyLoginUrl(detail.oneKeyLoginUrl ?? "");
      setRedirectUris(detail.redirectUris.length === 0 ? [""] : detail.redirectUris);
      setStatus(detail.status);
      setIsPublic(detail.isPublic);
      setReceivePush(detail.receivePush);
      setPushUrl(detail.pushUrl ?? "");
      setPushLogout(detail.pushLogout);
      setDirectTicket(detail.directTicket);
      setProxyCaptcha(detail.proxyCaptcha);
    } else if (mode === "create") {
      setClientId("");
      setName("");
      setLogo(null);
      setIntro("");
      setSecret("");
      setHomeUrl("");
      setOneKeyLoginUrl("");
      setRedirectUris([""]);
      setStatus("active");
      setIsPublic(true);
      setReceivePush(false);
      setPushUrl("");
      setPushLogout(false);
      setDirectTicket(false);
      setProxyCaptcha(false);
    }
  }, [open, detail, mode]);

  function pickLogo() {
    logoInputRef.current?.click();
  }

  function onLogoSelected(file: File | undefined) {
    if (file === undefined) {
      return;
    }
    if (!file.type.startsWith("image/")) {
      toast.error(i18n.t("console.applications.form.logoInvalid"));
      return;
    }
    if (file.size > LOGO_MAX_BYTES) {
      toast.error(i18n.t("console.applications.form.logoTooLarge"));
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === "string") {
        setLogo(reader.result);
      }
    };
    reader.readAsDataURL(file);
  }

  function updateRedirect(index: number, value: string) {
    setRedirectUris((previous) => previous.map((entry, i) => (i === index ? value : entry)));
  }

  function removeRedirect(index: number) {
    setRedirectUris((previous) => {
      const next = previous.filter((_, i) => i !== index);
      return next.length === 0 ? [""] : next;
    });
  }

  async function save() {
    if (name.trim() === "" || intro.trim() === "") {
      toast.error(i18n.t("console.applications.form.required"));
      return;
    }
    if (mode === "create") {
      if (!/^[a-z][a-z0-9._-]{2,63}$/.test(clientId.trim())) {
        toast.error(i18n.t("console.applications.form.invalidCode"));
        return;
      }
      if (secret.trim() === "") {
        toast.error(i18n.t("console.applications.form.secretRequired"));
        return;
      }
      if (logo === null) {
        toast.error(i18n.t("console.applications.form.logoRequired"));
        return;
      }
    }
    const uris = redirectUris.map((entry) => entry.trim()).filter((entry) => entry !== "");
    if (uris.length === 0) {
      toast.error(i18n.t("console.applications.form.redirectRequired"));
      return;
    }
    if (receivePush && pushUrl.trim() === "") {
      toast.error(i18n.t("console.applications.form.pushUrlRequired"));
      return;
    }
    setBusy(true);
    try {
      const payload = {
        name: name.trim(),
        logo: logo ?? undefined,
        intro: intro.trim(),
        homeUrl: homeUrl.trim() === "" ? undefined : homeUrl.trim(),
        oneKeyLoginUrl: oneKeyLoginUrl.trim() === "" ? undefined : oneKeyLoginUrl.trim(),
        redirectUris: uris,
        status,
        isPublic,
        receivePush,
        pushUrl: pushUrl.trim() === "" ? undefined : pushUrl.trim(),
        pushLogout: receivePush ? pushLogout : false,
        directTicket,
        proxyCaptcha
      };
      if (mode === "create") {
        await appsApi.createApplication({
          applicationCreateRequest: {
            ...payload,
            clientId: clientId.trim(),
            secret: secret.trim()
          }
        });
        toast.success(i18n.t("console.applications.form.created"));
      } else if (applicationId !== null) {
        await appsApi.updateApplication({
          applicationUpdateRequest: {
            ...payload,
            secret: secret.trim() === "" ? undefined : secret.trim()
          },
          id: applicationId
        });
        toast.success(i18n.t("console.applications.form.updated"));
      }
      onSaved();
      onOpenChange(false);
    } catch (failure) {
      toast.error(failureMessage(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-3xl">
        <DialogHeader>
          <DialogTitle>{i18n.t(mode === "create"
            ? "console.applications.form.createTitle"
            : "console.applications.form.editTitle")}
          </DialogTitle>
        </DialogHeader>
        {mode === "edit" && loading ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.applications.table.loading")}
          </p>
        ) : (
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor={clientIdInputId}>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.clientId")}
              </FieldLabel>
              <Input
                disabled={mode === "edit"}
                id={clientIdInputId}
                placeholder={i18n.t("console.applications.form.clientIdPlaceholder")}
                value={clientId}
                onChange={(event) => setClientId(event.target.value)}
              />
              <FieldDescription>{i18n.t("console.applications.form.invalidCode")}</FieldDescription>
            </Field>
            <Field>
              <FieldLabel htmlFor={nameId}>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.name")}
              </FieldLabel>
              <Input
                id={nameId}
                value={name}
                onChange={(event) => setName(event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel>
                {mode === "create" ? <span className="mr-0.5 text-destructive">*</span> : null}
                {i18n.t("console.applications.form.logo")}
              </FieldLabel>
              <div className="flex items-center gap-3">
                {logo === null ? (
                  <span className="flex size-14 items-center justify-center rounded-lg border border-dashed border-border text-xs text-muted-foreground">
                    —
                  </span>
                ) : (
                  <img alt="" className="size-14 rounded-lg object-cover" src={logo} />
                )}
                <Button size="sm" type="button" variant="outline" onClick={pickLogo}>
                  {i18n.t("console.applications.form.logoUpload")}
                </Button>
                <input
                  accept="image/*"
                  className="hidden"
                  ref={logoInputRef}
                  type="file"
                  onChange={(event) => {
                    onLogoSelected(event.target.files?.[0]);
                    event.target.value = "";
                  }}
                />
              </div>
              <FieldDescription>{i18n.t("console.applications.form.logoHint")}</FieldDescription>
            </Field>
            <Field>
              <FieldLabel htmlFor={introId}>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.intro")}
              </FieldLabel>
              <Textarea
                id={introId}
                rows={3}
                value={intro}
                onChange={(event) => setIntro(event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor={secretId}>
                {mode === "create" ? <span className="mr-0.5 text-destructive">*</span> : null}
                {i18n.t("console.applications.form.secret")}
              </FieldLabel>
              <div className="flex items-center gap-2">
                <Input
                  autoComplete="new-password"
                  className="font-mono"
                  id={secretId}
                  placeholder={mode === "edit"
                    ? i18n.t("console.applications.form.secretSaved")
                    : i18n.t("console.applications.form.secretPlaceholder")}
                  value={secret}
                  onChange={(event) => setSecret(event.target.value)}
                />
                <Button
                  size="sm"
                  type="button"
                  variant="outline"
                  onClick={() => setSecret(randomSecret())}
                >
                  {i18n.t("console.applications.form.random")}
                </Button>
              </div>
            </Field>
            <Field>
              <FieldLabel htmlFor={homeUrlId}>
                {i18n.t("console.applications.form.homeUrl")}
              </FieldLabel>
              <Input
                id={homeUrlId}
                placeholder="https://"
                value={homeUrl}
                onChange={(event) => setHomeUrl(event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor={oneKeyId}>
                {i18n.t("console.applications.form.oneKeyLoginUrl")}
              </FieldLabel>
              <Textarea
                id={oneKeyId}
                rows={3}
                value={oneKeyLoginUrl}
                onChange={(event) => setOneKeyLoginUrl(event.target.value)}
              />
              <FieldDescription>
                {i18n.t("console.applications.form.oneKeyLoginHint")}
              </FieldDescription>
            </Field>
            <Field>
              <FieldLabel>{i18n.t("console.applications.form.redirects")}</FieldLabel>
              <div className="flex flex-col gap-2">
                {redirectUris.map((entry, index) => (
                  <div className="flex items-center gap-2" key={index}>
                    <Input
                      placeholder="https://example.com/callback"
                      value={entry}
                      onChange={(event) => updateRedirect(index, event.target.value)}
                    />
                    <RowAction variant="link-destructive" onClick={() => removeRedirect(index)}>
                      <HugeiconsIcon data-icon="inline-start" icon={Delete02Icon} />
                      {i18n.t("console.applications.form.removeRedirect")}
                    </RowAction>
                  </div>
                ))}
                <div>
                  <Button
                    size="sm"
                    type="button"
                    variant="outline"
                    onClick={() => setRedirectUris((previous) => [...previous, ""])}
                  >
                    <HugeiconsIcon data-icon="inline-start" icon={Add01Icon} />
                    {i18n.t("console.applications.form.addRedirect")}
                  </Button>
                </div>
              </div>
              <FieldDescription>
                {i18n.t("console.applications.form.redirectHint")}
              </FieldDescription>
            </Field>
            <Field>
              <FieldLabel>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.status")}
              </FieldLabel>
              <ToggleGroup
                aria-label={i18n.t("console.applications.form.status")}
                deselectable={false}
                value={[status]}
                onValueChange={(values) =>
                  setStatus((values[0] as "active" | "disabled" | undefined) ?? "active")}
              >
                <ToggleGroupItem size="sm" value="active">
                  {i18n.t("console.applications.filters.statusActive")}
                </ToggleGroupItem>
                <ToggleGroupItem size="sm" value="disabled">
                  {i18n.t("console.applications.filters.statusDisabled")}
                </ToggleGroupItem>
              </ToggleGroup>
              <FieldDescription>{i18n.t("console.applications.form.statusHint")}</FieldDescription>
            </Field>
            <Field>
              <FieldLabel>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.visibility")}
              </FieldLabel>
              <ToggleGroup
                aria-label={i18n.t("console.applications.form.visibility")}
                deselectable={false}
                value={[isPublic ? "public" : "private"]}
                onValueChange={(values) => setIsPublic((values[0] ?? "public") === "public")}
              >
                <ToggleGroupItem size="sm" value="public">
                  {i18n.t("console.applications.form.publicApp")}
                </ToggleGroupItem>
                <ToggleGroupItem size="sm" value="private">
                  {i18n.t("console.applications.form.privateApp")}
                </ToggleGroupItem>
              </ToggleGroup>
              <FieldDescription>
                {i18n.t("console.applications.form.visibilityHint")}
              </FieldDescription>
            </Field>
            <Field>
              <FieldLabel>
                <span className="mr-0.5 text-destructive">*</span>
                {i18n.t("console.applications.form.receivePush")}
              </FieldLabel>
              <ToggleGroup
                aria-label={i18n.t("console.applications.form.receivePush")}
                deselectable={false}
                value={[receivePush ? "yes" : "no"]}
                onValueChange={(values) => setReceivePush((values[0] ?? "no") === "yes")}
              >
                <ToggleGroupItem size="sm" value="yes">
                  {i18n.t("console.applications.form.pushYes")}
                </ToggleGroupItem>
                <ToggleGroupItem size="sm" value="no">
                  {i18n.t("console.applications.form.pushNo")}
                </ToggleGroupItem>
              </ToggleGroup>
              <FieldDescription>{i18n.t("console.applications.form.pushHint")}</FieldDescription>
            </Field>
            <Field>
              <FieldLabel htmlFor={pushUrlId}>
                {i18n.t("console.applications.form.pushUrl")}
              </FieldLabel>
              <Input
                disabled={!receivePush}
                id={pushUrlId}
                placeholder="https://"
                value={pushUrl}
                onChange={(event) => setPushUrl(event.target.value)}
              />
            </Field>
            <Field>
              <label className="flex items-center gap-2 text-sm">
                <Checkbox
                  checked={pushLogout}
                  disabled={!receivePush}
                  onCheckedChange={(checked) => setPushLogout(checked === true)}
                />
                <span className="text-muted-foreground">
                  {i18n.t("console.applications.form.pushLogout")}:
                </span>
                {i18n.t("console.applications.form.pushLogoutLabel")}
              </label>
            </Field>
            <Field>
              <label className="flex items-center gap-2 text-sm">
                <Checkbox
                  checked={directTicket}
                  onCheckedChange={(checked) => setDirectTicket(checked === true)}
                />
                <span className="text-muted-foreground">
                  {i18n.t("console.applications.form.directTicket")}:
                </span>
                {i18n.t("console.applications.form.directTicketLabel")}
              </label>
            </Field>
            <Field>
              <label className="flex items-center gap-2 text-sm">
                <Checkbox
                  checked={proxyCaptcha}
                  onCheckedChange={(checked) => setProxyCaptcha(checked === true)}
                />
                <span className="text-muted-foreground">
                  {i18n.t("console.applications.form.proxyCaptcha")}:
                </span>
                {i18n.t("console.applications.form.proxyCaptchaLabel")}
              </label>
            </Field>
          </FieldGroup>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.applications.form.cancel")}
          </Button>
          <Button
            disabled={busy || (mode === "edit" && loading)}
            type="button"
            onClick={() => void save()}
          >
            {busy
              ? i18n.t("console.applications.form.saving")
              : i18n.t("console.applications.form.save")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}