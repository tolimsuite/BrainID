export type CreateUserProps = {
  visible: boolean;
  organization?: { id: string; name: string };
  onCancel: () => void;
  onFinish: (success: boolean, continued: boolean) => void;
};
