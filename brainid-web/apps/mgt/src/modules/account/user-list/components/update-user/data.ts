export type UpdateUserProps = {
  id?: string;
  visible: boolean;
  onCancel: () => void;
  afterClose: () => void;
  onFinish: (success: boolean) => void;
};
