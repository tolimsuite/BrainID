export interface OrganizationFormValues {
  parentId?: string;
  parentName?: string;
  type?: string;
  name?: string;
  code?: string;
  order?: number;
  desc?: string;
  id?: string;
}

export type CreateOrganizationFormProps = {
  visible: boolean;
  onCancel?: () => void;
  onFinish: (formData: OrganizationFormValues) => Promise<boolean | void>;
  currentNode?: { id: string; name: string };
};
