import { useCallback, useEffect, useState } from 'react';

import type { OrganizationView, TreeNodeView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { i18n } from '../../../../i18n';
import { fetchOrganizations, fetchOrganizationTree } from '../../../../services/organizations';
import { describeError } from '../../../../utils/errors';

export function useOrganizationsQuery() {
  const [rows, setRows] = useState<OrganizationView[]>([]);
  const [treeNodes, setTreeNodes] = useState<TreeNodeView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchOrganizations({ pageNumber: page, pageSize, orgName: search || undefined })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows ?? []);
        setTotal(result.total ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('organizations.loadFailed'));
        toast.error(i18n.t('organizations.loadFailed'), {
          id: 'organizations-load',
          description: message,
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [page, pageSize, search, reloadNonce]);

  useEffect(() => {
    let active = true;
    fetchOrganizationTree()
      .then((tree) => {
        if (active) {
          setTreeNodes(tree.nodes ?? []);
        }
      })
      .catch(() => {
        if (active) {
          setTreeNodes([]);
        }
      });
    return () => {
      active = false;
    };
  }, [reloadNonce]);

  const reload = useCallback(() => setReloadNonce((value) => value + 1), []);

  function submitSearch() {
    setPage(1);
    setSearch(searchInput.trim());
  }

  function changePageSize(size: number) {
    setPageSize(size);
    setPage(1);
  }

  function goToPreviousPage() {
    setPage((current) => Math.max(1, current - 1));
  }

  function goToNextPage() {
    setPage((current) => current + 1);
  }

  return {
    rows,
    treeNodes,
    total,
    totalPage,
    page,
    pageSize,
    searchInput,
    setSearchInput,
    loading,
    failed,
    reload,
    submitSearch,
    changePageSize,
    goToPreviousPage,
    goToNextPage
  };
}
