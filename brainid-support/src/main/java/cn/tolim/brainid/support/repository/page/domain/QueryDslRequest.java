package cn.tolim.brainid.support.repository.page.domain;

import com.querydsl.core.types.Predicate;
import lombok.Data;
import org.springframework.data.querydsl.QPageRequest;

@Data
public class QueryDslRequest {

  private Predicate predicate;

  private QPageRequest pageRequest;
}
