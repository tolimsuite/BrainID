import { useEffect, useState } from 'react';

import {
  fetchMilestones,
  fetchSecurityReport,
  type Milestone,
  type SecurityReport
} from '../services/security-dashboard';

export function useSecurityReport() {
  const [report, setReport] = useState<SecurityReport | null>(null);
  const [milestones, setMilestones] = useState<Milestone[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    Promise.all([fetchSecurityReport().catch(() => null), fetchMilestones().catch(() => [])])
      .then(([nextReport, nextMilestones]) => {
        if (active) {
          setReport(nextReport);
          setMilestones(Array.isArray(nextMilestones) ? nextMilestones : []);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return { report, milestones, loading };
}
