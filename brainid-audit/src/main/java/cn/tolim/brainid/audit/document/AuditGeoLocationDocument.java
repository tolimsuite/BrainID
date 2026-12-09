package cn.tolim.brainid.audit.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.GeoPointField;
import org.springframework.data.elasticsearch.core.geo.GeoPoint;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditGeoLocationDocument {

  @Field(type = FieldType.Keyword)
  private String ip;

  @Field(type = FieldType.Keyword, name = "continent_code")
  private String continentCode;

  @Field(type = FieldType.Keyword, name = "continent_name")
  private String continentName;

  @Field(type = FieldType.Keyword, name = "country_code")
  private String countryCode;

  @Field(type = FieldType.Keyword, name = "country_name")
  private String countryName;

  @Field(type = FieldType.Keyword, name = "province_code")
  private String provinceCode;

  @Field(type = FieldType.Keyword, name = "province_name")
  private String provinceName;

  @Field(type = FieldType.Keyword, name = "city_code")
  private String cityCode;

  @Field(type = FieldType.Keyword, name = "city_name")
  private String cityName;

  @GeoPointField private GeoPoint point;

  @Field(type = FieldType.Keyword)
  private String provider;

  @Field(type = FieldType.Keyword, name = "provider_name")
  private String providerName;
}