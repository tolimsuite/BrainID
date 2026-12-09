package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.GEO_LOCATION;
import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;
import static cn.tolim.brainid.core.setting.GeoIpProviderConstants.IPADDRESS_SETTING_NAME;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.setting.GeoIpProviderResult;
import cn.tolim.brainid.mgt.pojo.save.setting.GeoIpProviderSaveParam;
import cn.tolim.brainid.mgt.service.setting.GeoLocationSettingService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "IP geolocation database")
@RestController
@AllArgsConstructor
@RequestMapping(value = SETTING_PATH + "/geo_ip", produces = MediaType.APPLICATION_JSON_VALUE)
public class GeoIpLibraryController {

  @Operation(summary = "Get geolocation configuration")
  @GetMapping("config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<GeoIpProviderResult> getGeoIpLibrary() {
    return ApiRestResult.<GeoIpProviderResult>builder()
        .result(geoLocationSettingService.getGeoIpLibrary())
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Save geolocation configuration")
  @Audit(type = EventType.SAVE_GEO_LOCATION_SERVICE)
  @PostMapping("save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveGeoIpLibrary(
      @RequestBody @Validated GeoIpProviderSaveParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(geoLocationSettingService.saveGeoIpLibrary(param))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable geolocation service")
  @Audit(type = EventType.OFF_GEO_LOCATION_SERVICE)
  @PutMapping("/disable")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableGeoIpLibrary() {
    Boolean setting = geoLocationSettingService.removeSetting(IPADDRESS_SETTING_NAME);

    ApplicationContextHelp.refresh(GEO_LOCATION);
    return ApiRestResult.<Boolean>builder().result(setting).build();
  }

  @Operation(summary = "Query IP geolocation")
  @GetMapping(value = "/get_location")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<GeoLocation> getGeoLocation(@Parameter(description = "IP") String ip) {
    return ApiRestResult.<GeoLocation>builder()
        .result(geoLocationSettingService.getGeoLocation(ip))
        .build();
  }

  private GeoLocationSettingService geoLocationSettingService;
}
