package com.finances.domain.model;

import com.finances.domain.dto.user.UserSaveDto;
import com.finances.domain.dto.user.UserUpdateDto;
import jakarta.persistence.*;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(of = "id")
@Table(name = "users")
public class User implements UserDetails {

  @Serial private static final long serialVersionUID = 1L;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;

  private String email;

  private String password;

  private LocalDate birthDate;

  // transient: UserDetails é Serializable; o grafo de contas não faz parte do principal.
  @OneToMany(mappedBy = "ownerAccount")
  private transient Set<Account> lisAccounts = new HashSet<>();

  @CreationTimestamp private OffsetDateTime creationDate;

  @UpdateTimestamp private OffsetDateTime dateUpdate;

  public User(Long id, String name, String password, LocalDate birthDate) {
    this.id = id;
    this.name = name;
    this.password = password;
    this.birthDate = birthDate;
  }

  public User(UserSaveDto userDto) {
    this.name = userDto.name();
    this.password = userDto.password();
    this.email = userDto.email();
    this.birthDate = userDto.birthDate();
  }

  public User(UserUpdateDto userDto) {
    this.name = userDto.name();
    this.email = userDto.email();
    this.birthDate = userDto.birthDate();
  }

  public User(long userId) {
    this.id = userId;
  }

  public User(long userId, String name, String password, String email, LocalDate birthDate) {
    this.id = userId;
    this.name = name;
    this.password = password;
    this.email = email;
    this.birthDate = birthDate;
  }

  //    TODO
  //    implements groups and permissions
  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  @Override
  public String getUsername() {
    return this.email;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return true;
  }

  @Serial
  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
    in.defaultReadObject();
    lisAccounts = new HashSet<>();
  }
}
