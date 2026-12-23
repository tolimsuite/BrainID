export type ActionFilter = (action: string | readonly string[]) => boolean;

export function createActionFilter(grantedActions: readonly string[]): ActionFilter {
  return (action) => {
    if (typeof action === 'string') {
      return grantedActions.includes(action);
    }
    return action.some((item) => grantedActions.includes(item));
  };
}
