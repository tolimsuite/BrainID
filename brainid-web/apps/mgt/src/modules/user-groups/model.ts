export type GroupStatusFilter = "all" | "normal" | "disabled";

export interface UserGroupFilters {
  code: string;
  name: string;
  status: GroupStatusFilter;
}

export const DEFAULT_FILTERS: UserGroupFilters = {
  code: "",
  name: "",
  status: "all"
};