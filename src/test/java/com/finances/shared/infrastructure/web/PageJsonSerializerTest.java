package com.finances.shared.infrastructure.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class PageJsonSerializerTest {

  @Test
  void shouldSerializeSpringPageContract() throws Exception {
    SimpleModule module = new SimpleModule();
    module.addSerializer((Class<Page<?>>) (Class<?>) Page.class, new PageJsonSerializer());
    ObjectMapper mapper = new ObjectMapper().registerModule(module);

    Page<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(0, 2), 5);
    String json = mapper.writeValueAsString(page);

    assertTrue(json.contains("\"content\":[\"a\",\"b\"]"));
    assertTrue(json.contains("\"size\":2"));
    assertTrue(json.contains("\"totalElements\":5"));
    assertEquals(3, page.getTotalPages());
  }
}
