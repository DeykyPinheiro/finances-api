package com.finances.shared.infrastructure.web;

import lombok.Getter;

@Getter
public enum ProblemType {
  RESOURCE_NOT_FOUND("/recurso-nao-encontrado", "recurso nao encontrado"),
  INVALID_DATA("/dados-invalidos", "dados invalidos");

  private final String title;
  private final String uri;

  ProblemType(String path, String title) {
    this.uri = "URI_AQUI_NO_BACKEND" + path;
    this.title = title;
  }
}
