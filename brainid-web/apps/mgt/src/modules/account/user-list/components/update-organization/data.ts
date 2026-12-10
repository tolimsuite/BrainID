export type UpdateOrganizationFormProps = {
  visible: boolean;
  onCancel?: () => void;
  onFinish: (formData: {
    id: string;
    name?: string;
    type?: string;
    order?: number;
    desc?: string;
  }) => Promise<boolean | void>;
  currentNode?: string;
};
