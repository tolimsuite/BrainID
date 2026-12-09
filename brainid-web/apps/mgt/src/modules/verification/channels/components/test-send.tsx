import { Button } from "@brainid/share-ui";

import { i18n } from "../../../../i18n";

export function TestSend({
  disabled,
  onTest
}: Readonly<{ disabled: boolean; onTest: () => void }>) {
  return (
    <div className="grid grid-cols-[150px_minmax(0,1fr)] items-start gap-x-4">
      <div className="pt-0.5 text-right text-sm text-foreground">
        {i18n.t("console.verificationChannels.test.label")}:
      </div>
      <div className="flex flex-col gap-1.5">
        <Button
          className="h-auto w-fit p-0"
          disabled={disabled}
          type="button"
          variant="link"
          onClick={onTest}
        >
          {i18n.t("console.verificationChannels.test.action")}
        </Button>
        <p className="text-xs leading-5 text-muted-foreground">
          {i18n.t("console.verificationChannels.test.hint")}
        </p>
      </div>
    </div>
  );
}