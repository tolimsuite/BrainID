package cn.tolim.brainid.mgt.pojo.query.analysis;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.Period;
import lombok.Data;
import lombok.Getter;
import org.springframework.format.annotation.DateTimeFormat;

@Data
@Schema(description = "Statistics query parameters")
public class AnalysisQuery implements Serializable {

  @NotNull(message = "{validation.mgt.start_date.required}")
  @Schema(description = "Start date")
  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime startTime;

  @NotNull(message = "{validation.mgt.end_date.required}")
  @Schema(description = "End date")
  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime endTime;

  public Interval getTimeInterval() {
    Period interval = Period.between(startTime.toLocalDate(), endTime.toLocalDate());
    boolean today = interval.getDays() < 1;
    boolean isDay = interval.getMonths() < 1;
    return today ? Interval.HOUR : isDay ? Interval.DAY : Interval.MONTH;
  }

  @Getter
  public enum Interval {
    HOUR("hour", "%H:00"),

    DAY("day", "%d"),

    MONTH("month", "%m");

    private final String type;
    private final String format;

    Interval(String type, String format) {
      this.type = type;
      this.format = format;
    }
  }
}
