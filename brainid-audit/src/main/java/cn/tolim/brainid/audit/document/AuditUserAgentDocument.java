package cn.tolim.brainid.audit.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditUserAgentDocument {

  @Field(type = FieldType.Keyword, name = "device_type")
  private String deviceType;

  @Field(type = FieldType.Keyword)
  private String platform;

  @Field(type = FieldType.Keyword, name = "platform_version")
  private String platformVersion;

  @Field(type = FieldType.Keyword)
  private String browser;

  @Field(type = FieldType.Keyword, name = "browser_type")
  private String browserType;

  @Field(type = FieldType.Keyword, name = "browser_major_version")
  private String browserMajorVersion;
}