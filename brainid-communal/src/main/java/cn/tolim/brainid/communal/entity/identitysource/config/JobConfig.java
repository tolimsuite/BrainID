package cn.tolim.brainid.communal.entity.identitysource.config;

import static com.cronutils.model.field.expression.FieldExpressionFactory.*;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import com.cronutils.builder.CronBuilder;
import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.expression.Every;
import com.cronutils.model.field.expression.FieldExpression;
import com.cronutils.model.field.value.IntegerFieldValue;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;

@Slf4j
@Data
@Schema(description = "Job configuration")
@AllArgsConstructor
@NoArgsConstructor
public class JobConfig implements Serializable {

  @Serial private static final long serialVersionUID = -1L;

  @Parameter(description = "Job execution mode")
  @NotNull(message = "{validation.communal.job_config.execution_mode.required}")
  private Mode mode;

  @NotNull(message = "{validation.communal.job_config.execution_weekday.required}")
  @Parameter(description = "Job execution weekday")
  private List<DayOfWeek> dayOfWeek;

  @Parameter(description = "Job execution value")
  @NotEmpty(message = "{validation.communal.job_config.execution_value.required}")
  @JsonAlias({"time", "interval"})
  private String value;

  public enum Mode {
    period,

    timed
  }

  public enum DayOfWeek {
    always(between(1, 7)),

    monday(on(1)),

    tuesday(on(2)),

    wednesday(on(3)),

    thursday(on(4)),

    friday(on(5)),

    saturday(on(6)),

    sunday(on(7));

    private final FieldExpression code;

    DayOfWeek(FieldExpression code) {
      this.code = code;
    }

    public FieldExpression getCode() {
      return code;
    }
  }

  @JsonIgnore
  public String getCronExpression(CronType cronType) {
    if (!(cronType.equals(CronType.SPRING) || cronType.equals(CronType.QUARTZ))) {
      throw new BrainIdException(Messages.get("error.communal.job_config.unsupported_cron_type", cronType));
    }

    FieldExpression hour = always();

    FieldExpression minute = always();

    FieldExpression second = always();

    FieldExpression dayOfWeek = null;
    if (this.dayOfWeek.contains(DayOfWeek.always)) {
      dayOfWeek = DayOfWeek.always.getCode();
    } else {
      for (DayOfWeek week : this.dayOfWeek) {
        if (Objects.isNull(dayOfWeek)) {
          dayOfWeek = week.getCode();
          continue;
        }
        dayOfWeek = dayOfWeek.and(week.getCode());
      }
    }

    if (mode.equals(Mode.timed)) {
      LocalTime time = LocalTime.parse(value, DateTimeFormatter.ofPattern("H[H]:mm:ss"));
      hour = on(time.getHour());
      minute = on(time.getMinute());
      second = on(time.getSecond());
    }

    if (mode.equals(Mode.period)) {
      hour = new Every(on(0), new IntegerFieldValue(Integer.parseInt(value)));
      minute = on(0);
      second = on(0);
    }

    CronBuilder cronBuilder =
        CronBuilder.cron(CronDefinitionBuilder.instanceDefinitionFor(cronType))
            .withSecond(second)
            .withMinute(minute)
            .withHour(hour)
            .withDoM(questionMark())
            .withMonth(always())
            .withDoW(dayOfWeek);
    Cron cron = cronBuilder.instance();

    String cronAsString = cron.asString();

    CronExpression parse = CronExpression.parse(cronAsString);
    log.debug(Messages.get("log.communal.job_config.cron_expression", parse));
    return parse.toString();
  }
}
