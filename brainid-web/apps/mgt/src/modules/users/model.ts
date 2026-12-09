export type StatusFilter = "all" | "active" | "disabled";
export type SourceFilter = "all" | "backend" | "sync";
export type SortOption = "recent_created" | "recent_login" | "login_count";
export type DepartmentScope = "subtree" | "own";

export interface UserFilters {
  departmentScope: DepartmentScope;
  email: string;
  id: string;
  name: string;
  organizationId: string | null;
  phone: string;
  sort: SortOption;
  source: SourceFilter;
  status: StatusFilter;
}

export const DEFAULT_FILTERS: UserFilters = {
  departmentScope: "subtree",
  email: "",
  id: "",
  name: "",
  organizationId: null,
  phone: "",
  sort: "recent_created",
  source: "all",
  status: "all"
};