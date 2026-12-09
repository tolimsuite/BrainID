export type AppStatusFilter = "all" | "active" | "disabled";
export type VisibilityFilter = "all" | "public" | "private";
export type PushFilter = "all" | "yes" | "no";
export type AppSortOption = "default" | "latest" | "earliest" | "status" | "visibility";

export interface ApplicationFilters {
  clientId: string;
  id: string;
  name: string;
  push: PushFilter;
  sort: AppSortOption;
  status: AppStatusFilter;
  visibility: VisibilityFilter;
}

export const DEFAULT_FILTERS: ApplicationFilters = {
  clientId: "",
  id: "",
  name: "",
  push: "all",
  sort: "default",
  status: "all",
  visibility: "all"
};
