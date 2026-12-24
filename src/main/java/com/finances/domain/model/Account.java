package com.finances.domain.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(of = "id")
@Table(name = "account")
public class Account {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne
  @JoinColumn(name = "user_id")
  User ownerAccount;

  private String bank;

  @OneToMany(mappedBy = "ownerTransaction")
  List<Transaction> transactionList = new ArrayList<>();

  @CreationTimestamp private OffsetDateTime creationDate;

  @UpdateTimestamp private OffsetDateTime dateUpdate;
}
