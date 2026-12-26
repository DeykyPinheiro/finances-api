package com.finances.user.infrastructure.web;

import com.finances.shared.api.pagination.PageQuery;
import com.finances.shared.api.pagination.PageResult;
import com.finances.user.api.dto.UserDto;
import com.finances.user.api.dto.UserListDto;
import com.finances.user.api.dto.UserSaveDto;
import com.finances.user.api.dto.UserUpdateDto;
import com.finances.user.application.UserApplicationService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
public class UserController {

  private final UserApplicationService userApplicationService;

  public UserController(UserApplicationService userApplicationService) {
    this.userApplicationService = userApplicationService;
  }

  @PostMapping
  @Transactional
  public ResponseEntity<UserDto> save(@RequestBody @Valid UserSaveDto userDto) {
    UserDto user = userApplicationService.save(userDto);
    return ResponseEntity.created(URI.create("/users/" + user.id())).body(user);
  }

  @GetMapping
  public ResponseEntity<Page<UserListDto>> list(Pageable pageable) {
    PageResult<UserListDto> result =
        userApplicationService.list(
            new PageQuery(pageable.getPageNumber(), pageable.getPageSize()));
    Page<UserListDto> page = new PageImpl<>(result.content(), pageable, result.totalElements());
    return ResponseEntity.ok(page);
  }

  @GetMapping("/{userId}")
  public ResponseEntity<UserDto> findById(@PathVariable Long userId) {
    return ResponseEntity.ok(userApplicationService.findById(userId));
  }

  @DeleteMapping("/{userId}")
  @Transactional
  public ResponseEntity<Void> delete(@PathVariable Long userId) {
    userApplicationService.delete(userId);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/{userId}")
  @Transactional
  public ResponseEntity<UserDto> update(
      @PathVariable Long userId, @RequestBody @Valid UserUpdateDto userDto) {
    return ResponseEntity.ok(userApplicationService.update(userId, userDto));
  }
}
