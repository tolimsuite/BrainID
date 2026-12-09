package cn.tolim.brainid.audit.document;

import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "brainid-audit", createIndex = false)
public class AuditDocument {

  @Id private String id;

  @Field(type = FieldType.Keyword, name = "request_id")
  private String requestId;

  @Field(type = FieldType.Keyword, name = "session_id")
  private String sessionId;

  @Field(type = FieldType.Object)
  private AuditActorDocument actor;

  @Field(type = FieldType.Object)
  private AuditEventDocument event;

  @Field(type = FieldType.Object)
  private List<AuditTargetDocument> targets;

  @Field(type = FieldType.Object, name = "user_agent")
  private AuditUserAgentDocument userAgent;

  @Field(type = FieldType.Object, name = "geo_location")
  private AuditGeoLocationDocument geoLocation;

  @Field(type = FieldType.Date, name = "@timestamp")
  private Instant timestamp;
}