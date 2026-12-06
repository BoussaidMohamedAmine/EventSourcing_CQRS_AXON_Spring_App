package ma.sdia.accounts.query.entities;

import jakarta.persistence.*;
import lombok.*;
import ma.sdia.accounts.commons.enums.AccountStatus;

import java.time.Instant;

/** Modèle de lecture : projection de l'état courant d'un compte. */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Account {
    @Id
    private String id;
    private Instant createdAt;
    private double balance;
    private String currency;
    @Enumerated(EnumType.STRING)
    private AccountStatus status;
}
