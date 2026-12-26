package com.finances.user.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finances.shared.api.exception.BusinessException;
import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
import com.finances.shared.infrastructure.web.ApiExceptionHandler;
import com.finances.user.api.dto.UserDto;
import com.finances.user.api.dto.UserListDto;
import com.finances.user.api.dto.UserSaveDto;
import com.finances.user.api.dto.UserUpdateDto;
import com.finances.user.api.exception.UserNotFoundException;
import com.finances.user.application.UserApplicationService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

  @Mock private UserApplicationService userApplicationService;

  private MockMvc mockMvc;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().findAndRegisterModules();
    mockMvc =
        MockMvcBuilders.standaloneSetup(new UserController(userApplicationService))
            .setControllerAdvice(new ApiExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();
  }

  @Test
  void shouldCreateFindListUpdateAndDeleteUser() throws Exception {
    LocalDate birth = LocalDate.of(1995, 5, 10);
    UserDto dto = new UserDto(1L, "Deyky", "deyky@test.com", birth);
    when(userApplicationService.save(any(UserSaveDto.class))).thenReturn(dto);
    when(userApplicationService.findById(1L)).thenReturn(dto);
    when(userApplicationService.list(any(PageQuery.class)))
        .thenReturn(
            new PageResult<>(
                List.of(new UserListDto(1L, "Deyky", "deyky@test.com", birth)), 0, 20, 1, 1));
    when(userApplicationService.update(eq(1L), any(UserUpdateDto.class))).thenReturn(dto);
    doNothing().when(userApplicationService).delete(1L);

    mockMvc
        .perform(
            post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new UserSaveDto("Deyky", "123456", "deyky@test.com", birth))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(1));

    mockMvc
        .perform(get("/users/1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Deyky"));
    mockMvc
        .perform(get("/users"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(1));
    mockMvc
        .perform(
            put("/users/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new UserUpdateDto("Deyky", null, null))))
        .andExpect(status().isOk());
    mockMvc.perform(delete("/users/1")).andExpect(status().isNoContent());
  }

  @Test
  void shouldReturn400And404ViaApiExceptionHandler() throws Exception {
    when(userApplicationService.findById(99L)).thenThrow(new UserNotFoundException(99L));
    when(userApplicationService.findById(100L)).thenThrow(new BusinessException("erro de negócio"));

    mockMvc
        .perform(
            post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"password\":\"\",\"email\":\"bad\",\"birthDate\":null}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.objects").isArray());

    mockMvc.perform(get("/users/99")).andExpect(status().isNotFound());
    mockMvc.perform(get("/users/100")).andExpect(status().isBadRequest());
  }
}
