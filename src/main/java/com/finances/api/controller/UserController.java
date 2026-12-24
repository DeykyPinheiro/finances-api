package com.finances.api.controller;

import com.finances.domain.dto.user.UserDto;
import com.finances.domain.dto.user.UserListDto;
import com.finances.domain.dto.user.UserSaveDto;
import com.finances.domain.dto.user.UserUpdateDto;
import com.finances.domain.service.UserService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

  private UserService userService;

  @Autowired
  public UserController(UserService userService) {
    this.userService = userService;
  }

  @PostMapping
  public ResponseEntity<UserDto> save(@RequestBody @Valid UserSaveDto userDto) {
    UserDto user = userService.save(userDto);
    return ResponseEntity.created(URI.create("/users/" + user.id())).body(user);
  }

  @GetMapping
  public ResponseEntity<Page<UserListDto>> list(Pageable pageable) {
    return ResponseEntity.ok(userService.list(pageable));
  }

  @GetMapping("/{userId}")
  public ResponseEntity<UserDto> findById(@PathVariable Long userId) {
    return ResponseEntity.ok(userService.findById(userId));
  }

  @DeleteMapping("/{userId}")
  public ResponseEntity<Void> delete(@PathVariable Long userId) {
    userService.delete(userId);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/{userId}")
  public ResponseEntity<UserDto> update(
      @PathVariable Long userId, @RequestBody @Valid UserUpdateDto userDto) {
    return ResponseEntity.ok(userService.update(userId, userDto));
  }
}
