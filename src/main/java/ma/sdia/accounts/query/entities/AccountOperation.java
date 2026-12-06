package ma.sdia.accounts.query.entities;

import jakarta.persistence.*;
import lombok.*;
import ma.sdia.accounts.commons.enums.OperationType;

import java.time.Instant;

/** Modèle de lecture : une ligne du relevé (crédit / débit). */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountOperation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Instant date;
    private double amount;
    @Enumerated(EnumType.STRING)
    private OperationType type;
    @ManyToOne(fetch = FetchType.EAGER)
    private Account account;
}
