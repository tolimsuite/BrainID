package cn.tolim.brainid.mgt.service.analysis;

import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import cn.tolim.brainid.audit.repository.result.AuthnZoneResult;
import cn.tolim.brainid.mgt.pojo.query.analysis.AnalysisQuery;
import cn.tolim.brainid.mgt.pojo.result.analysis.AppVisitRankResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.AuthnHotProviderResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.OverviewResult;
import java.util.List;

public interface AnalysisService {

  OverviewResult overview();

  List<AuthnQuantityResult> authnQuantity(AnalysisQuery params);

  List<AppVisitRankResult> appVisitRank(AnalysisQuery params);

  List<AuthnHotProviderResult> authnHotProvider(AnalysisQuery params);

  List<AuthnZoneResult> authnZone(AnalysisQuery params);
}
