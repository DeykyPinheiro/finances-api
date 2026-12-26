package com.finances.shared.api.pagination;

public record PageQuery(int page, int size) {

  public PageQuery {
    if (page < 0) {
      throw new IllegalArgumentException("O índice da página não pode ser negativo.");
    }
    if (size <= 0) {
      throw new IllegalArgumentException("O tamanho da página deve ser maior que zero.");
    }
  }
}
