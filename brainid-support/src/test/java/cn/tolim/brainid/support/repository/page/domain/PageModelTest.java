package cn.tolim.brainid.support.repository.page.domain;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class PageModelTest {

  private final Validator validator =
      Validation.buildDefaultValidatorFactory().getValidator();

  @Test
  void acceptsTheDefaults() {
    assertThat(validator.validate(new PageModel())).isEmpty();
  }

  @Test
  void rejectsPageSizeAboveTheLimit() {
    PageModel model = new PageModel();
    model.setPageSize(1_000_000);

    assertThat(validator.validate(model)).isNotEmpty();
  }

  @Test
  void rejectsNonPositivePageValues() {
    PageModel model = new PageModel();
    model.setCurrent(0);
    model.setPageSize(0);

    assertThat(validator.validate(model)).hasSize(2);
  }

  @Test
  void rejectsOverlongSortAndFilterLists() {
    PageModel model = new PageModel();
    for (int index = 0; index < 11; index++) {
      PageModel.Sort sort = new PageModel.Sort();
      sort.setSorter("event_time");
      model.getSorts().add(sort);
    }

    assertThat(validator.validate(model)).isNotEmpty();
  }

  @Test
  void rejectsInvalidSortFields() {
    PageModel model = new PageModel();
    PageModel.Sort sort = new PageModel.Sort();
    sort.setSorter("event_time; DROP TABLE users");
    model.getSorts().add(sort);

    assertThat(validator.validate(model)).isNotEmpty();
  }

  @Test
  void acceptsLimitAndIdentifierShapedSortFields() {
    PageModel model = new PageModel();
    model.setPageSize(200);
    PageModel.Sort sort = new PageModel.Sort();
    sort.setSorter("event_time");
    model.getSorts().add(sort);

    assertThat(validator.validate(model)).isEmpty();
  }
}
