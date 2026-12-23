export interface TreeDataNode {
  id: string;
  children?: TreeDataNode[];
  isLeaf?: boolean;
  disabled?: boolean;
  [key: string]: unknown;
}

export function updateTreeData<T extends TreeDataNode>(
  list: T[],
  key: string | number,
  children: T[],
  disabledId?: string
): T[] {
  return list.map((node) => {
    const disabled = node.id === disabledId;
    const nextChildren = children.map((child) =>
      child.id === disabledId ? { ...child, isLeaf: true, disabled: true } : child
    );
    if (node.id === key) {
      return { ...node, disabled, isLeaf: false, children: disabled ? [] : nextChildren } as T;
    }
    if (node.children) {
      return {
        ...node,
        disabled,
        children: disabled ? [] : updateTreeData(node.children as T[], key, children, disabledId)
      } as T;
    }
    return node;
  });
}

export function getTreeAllKeys(list: ReadonlyArray<TreeDataNode>): string[] {
  const keys: string[] = [];
  for (const node of list) {
    keys.push(node.id);
    if (node.children) {
      keys.push(...getTreeAllKeys(node.children));
    }
  }
  return keys;
}
