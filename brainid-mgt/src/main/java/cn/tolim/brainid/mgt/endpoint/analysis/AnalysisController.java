package cn.tolim.brainid.mgt.endpoint.analysis;

import static cn.tolim.brainid.communal.constant.AnalysisConstants.ANALYSIS_PATH;

import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import cn.tolim.brainid.audit.repository.result.AuthnZoneResult;
import cn.tolim.brainid.mgt.pojo.query.analysis.AnalysisQuery;
import cn.tolim.brainid.mgt.pojo.result.analysis.AppVisitRankResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.AuthnHotProviderResult;
import cn.tolim.brainid.mgt.pojo.result.analysis.OverviewResult;
import cn.tolim.brainid.mgt.service.analysis.AnalysisService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "Statistics")
@RestController
@RequestMapping(ANALYSIS_PATH)
public class AnalysisController {

  @GetMapping("/overview")
  @Operation(summary = "Overview")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<OverviewResult> overview() {
    return ApiRestResult.ok(analysisService.overview());
  }

  @GetMapping("/authn/quantity")
  @Operation(summary = "Authentication count")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AuthnQuantityResult>> authnQuantity(@Validated AnalysisQuery query) {
    return ApiRestResult.ok(analysisService.authnQuantity(query));
  }

  @GetMapping("/authn/hot_provider")
  @Operation(summary = "Top identity providers")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AuthnHotProviderResult>> authnHotProvider(
      @Validated AnalysisQuery query) {
    return ApiRestResult.ok(analysisService.authnHotProvider(query));
  }

  @GetMapping("/authn/zone")
  @Operation(summary = "Login region")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AuthnZoneResult>> authnZone(@Validated AnalysisQuery query) {
    return ApiRestResult.ok(analysisService.authnZone(query));
  }

  @GetMapping("/app/visit_rank")
  @Operation(summary = "App access ranking")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AppVisitRankResult>> appVisitRank(@Validated AnalysisQuery query) {
    return ApiRestResult.ok(analysisService.appVisitRank(query));
  }

  private final AnalysisService analysisService;

  public AnalysisController(AnalysisService analysisService) {
    this.analysisService = analysisService;
  }
}
