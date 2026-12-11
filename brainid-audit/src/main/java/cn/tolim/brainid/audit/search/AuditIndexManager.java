package cn.tolim.brainid.audit.search;

import cn.tolim.brainid.audit.constant.AuditIndex;
import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.document.Document;
import org.springframework.data.elasticsearch.core.index.PutIndexTemplateRequest;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuditIndexManager {

  public void save(AuditDocument document, LocalDate date) {
    ensureTemplate();
    elasticsearchOperations.save(document, IndexCoordinates.of(AuditIndex.dailyIndex(date)));
  }

  private void ensureTemplate() {
    if (templateReady.get()) {
      return;
    }
    synchronized (this) {
      if (templateReady.get()) {
        return;
      }
      IndexOperations indexOperations = elasticsearchOperations.indexOps(AuditDocument.class);
      Document mapping = indexOperations.createMapping(AuditDocument.class);
      PutIndexTemplateRequest request =
          PutIndexTemplateRequest.builder()
              .withName(AuditIndex.TEMPLATE_NAME)
              .withIndexPatterns(AuditIndex.SEARCH_PATTERN)
              .withMapping(mapping)
              .build();
      if (!indexOperations.putIndexTemplate(request)) {
        throw new IllegalStateException(
            Messages.get("error.audit.index_template_create_failed", AuditIndex.TEMPLATE_NAME));
      }
      templateReady.set(true);
    }
  }

  private final ElasticsearchOperations elasticsearchOperations;

  private final AtomicBoolean templateReady = new AtomicBoolean();
}