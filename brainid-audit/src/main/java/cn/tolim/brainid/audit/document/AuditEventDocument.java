package cn.tolim.brainid.audit.document;

import java.time.Instant;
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
public class AuditEventDocument {

  @Field(type = FieldType.Keyword)
  private String type;

  @Field(type = FieldType.Text)
  private String param;

  @Field(type = FieldType.Text)
  private String content;

  @Field(type = FieldType.Text)
  private String result;

  @Field(type = FieldType.Date)
  private Instant time;

  @Field(type = FieldType.Keyword)
  private String status;
}