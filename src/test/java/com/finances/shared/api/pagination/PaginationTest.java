package com.finances.shared.api.pagination;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class PaginationTest {

  @Test
  void shouldCreateValidPageQuery() {
    PageQuery query = new PageQuery(0, 10);
    assertEquals(0, query.page());
    assertEquals(10, query.size());
  }

  @Test
  void shouldRejectNegativePageIndex() {
    assertThrows(IllegalArgumentException.class, () -> new PageQuery(-1, 10));
  }

  @Test
  void shouldRejectNonPositivePageSize() {
    assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, 0));
    assertThrows(IllegalArgumentException.class, () -> new PageQuery(0, -5));
  }

  @Test
  void shouldMapPageResultContent() {
    PageResult<Integer> original = new PageResult<>(List.of(1, 2), 0, 2, 2, 1);
    PageResult<String> mapped = original.map(String::valueOf);
    assertEquals(List.of("1", "2"), mapped.content());
    assertEquals(0, mapped.page());
    assertEquals(2, mapped.size());
    assertEquals(2, mapped.totalElements());
    assertEquals(1, mapped.totalPages());
  }
}
