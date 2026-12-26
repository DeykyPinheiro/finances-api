package com.finances.shared.api.pagination;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public record PageResult<T>(
    List<T> content, int page, int size, long totalElements, int totalPages) {

  public PageResult {
    content = List.copyOf(Objects.requireNonNull(content, "content não pode ser nulo"));
  }

  public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
    Objects.requireNonNull(mapper, "mapper não pode ser nulo");
    List<R> mapped = content.stream().map(mapper).collect(java.util.stream.Collectors.toList());
    return new PageResult<>(mapped, page, size, totalElements, totalPages);
  }
}
