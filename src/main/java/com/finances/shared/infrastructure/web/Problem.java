package com.finances.shared.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Problem {

  private final Integer status;
  private final String type;
  private final String title;
  private final String detail;
  private final List<FieldIssue> objects;
  private final OffsetDateTime date;

  @Getter
  @Builder
  public static class FieldIssue {

    private final String name;
    private final String userMessage;
  }
}
