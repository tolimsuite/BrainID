export type UpdateOrganizationFormProps = {
  visible: boolean;
  onCancel?: () => void;
  onFinish: (formData: {
    id: string;
    name?: string;
    type?: string;
    order?: number;
    desc?: string;
    customFields?: Record<string, unknown>;
  }) => Promise<boolean | void>;
  currentNode?: string;
};
