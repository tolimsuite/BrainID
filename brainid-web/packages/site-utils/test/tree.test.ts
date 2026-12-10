import { describe, expect, it } from 'vitest';

import { getTreeAllKeys, updateTreeData } from '../src/tree';
import type { TreeDataNode } from '../src/tree';

const tree: TreeDataNode[] = [
  { id: '1', children: [{ id: '1-1' }] },
  { id: '2' }
];

describe('updateTreeData', () => {
  it('attaches children to the target node', () => {
    const result = updateTreeData(tree, '2', [{ id: '2-1' }]);
    expect(result[1]?.children).toEqual([{ id: '2-1' }]);
    expect(result[1]?.isLeaf).toBe(false);
  });

  it('updates nodes nested deeper in the tree', () => {
    const result = updateTreeData(tree, '1-1', [{ id: '1-1-1' }]);
    expect(result[0]?.children?.[0]?.children).toEqual([{ id: '1-1-1' }]);
  });

  it('keeps unrelated subtrees unchanged', () => {
    const result = updateTreeData(tree, '2', []);
    expect(result[0]?.id).toBe('1');
    expect(result[0]?.children).toEqual([{ id: '1-1' }]);
    expect(result[0]?.isLeaf).toBeUndefined();
  });

  it('marks the disabled node and drops its children', () => {
    const result = updateTreeData(tree, '1', [{ id: 'x' }], '1');
    expect(result[0]?.children).toEqual([]);
    expect(result[0]?.disabled).toBe(true);
  });

  it('marks a disabled child inside the new children', () => {
    const result = updateTreeData(tree, '2', [{ id: 'x' }, { id: 'disabled' }], 'disabled');
    expect(result[1]?.children).toEqual([
      { id: 'x' },
      { id: 'disabled', isLeaf: true, disabled: true }
    ]);
  });
});

describe('getTreeAllKeys', () => {
  it('collects every node id', () => {
    expect(getTreeAllKeys(tree)).toEqual(['1', '1-1', '2']);
  });

  it('returns an empty array for an empty tree', () => {
    expect(getTreeAllKeys([])).toEqual([]);
  });
});
