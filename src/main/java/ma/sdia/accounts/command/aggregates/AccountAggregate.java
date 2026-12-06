package ma.sdia.accounts.command.aggregates;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.sdia.accounts.command.commands.AddAccountCommand;
import ma.sdia.accounts.command.commands.CreditAccountCommand;
import ma.sdia.accounts.command.commands.DebitAccountCommand;
import ma.sdia.accounts.command.commands.UpdateAccountStatusCommand;
import ma.sdia.accounts.commons.enums.AccountStatus;
import ma.sdia.accounts.commons.events.*;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

/**
 * Agrégat Event Sourcé.
 *  - @CommandHandler   : fonction de DÉCISION (règles métier -> émission d'événements)
 *  - @EventSourcingHandler : fonction d'ÉVOLUTION (mutation de l'état à partir des événements)
 * L'état n'est jamais modifié dans un CommandHandler.
 */
@Aggregate
@Getter
@NoArgsConstructor // requis par Axon pour reconstruire l'agrégat à partir de l'Event Store
@Slf4j
public class AccountAggregate {

    @AggregateIdentifier
    private String accountId;
    private double currentBalance;
    private String currency;
    private AccountStatus status;

    /* ===================== Fonctions de décision ===================== */

    @CommandHandler
    public AccountAggregate(AddAccountCommand command) {
        log.info("AddAccountCommand reçue : {}", command);
        if (command.getInitialBalance() < 0)
            throw new IllegalArgumentException("Le solde initial ne peut pas être négatif");
        if (command.getCurrency() == null || command.getCurrency().isBlank())
            throw new IllegalArgumentException("La devise est obligatoire");
        AggregateLifecycle.apply(new AccountCreatedEvent(
                command.getId(), command.getInitialBalance(), command.getCurrency(), AccountStatus.CREATED));
        // Une fois créé, le compte est activé
        AggregateLifecycle.apply(new AccountActivatedEvent(command.getId(), AccountStatus.ACTIVATED));
    }

    @CommandHandler
    public void handle(CreditAccountCommand command) {
        log.info("CreditAccountCommand reçue : {}", command);
        requireActivated();
        if (command.getAmount() <= 0)
            throw new IllegalArgumentException("Le montant doit être strictement positif");
        AggregateLifecycle.apply(new AccountCreditedEvent(command.getId(), command.getAmount()));
    }

    @CommandHandler
    public void handle(DebitAccountCommand command) {
        log.info("DebitAccountCommand reçue : {}", command);
        requireActivated();
        if (command.getAmount() <= 0)
            throw new IllegalArgumentException("Le montant doit être strictement positif");
        if (command.getAmount() > currentBalance)
            throw new IllegalStateException("Solde insuffisant : solde=" + currentBalance + ", montant=" + command.getAmount());
        AggregateLifecycle.apply(new AccountDebitedEvent(command.getId(), command.getAmount()));
    }

    @CommandHandler
    public void handle(UpdateAccountStatusCommand command) {
        log.info("UpdateAccountStatusCommand reçue : {}", command);
        if (command.getStatus() == null)
            throw new IllegalArgumentException("Le nouveau statut est obligatoire");
        if (command.getStatus() == status)
            throw new IllegalStateException("Le compte est déjà dans l'état " + status);
        if (command.getStatus() == AccountStatus.CREATED)
            throw new IllegalStateException("Impossible de revenir à l'état CREATED");
        AggregateLifecycle.apply(new AccountStatusUpdatedEvent(command.getId(), status, command.getStatus()));
    }

    private void requireActivated() {
        if (status != AccountStatus.ACTIVATED)
            throw new IllegalStateException("Opération refusée : le compte n'est pas activé (statut actuel : " + status + ")");
    }

    /* ===================== Fonctions d'évolution ===================== */

    @EventSourcingHandler
    public void on(AccountCreatedEvent event) {
        this.accountId = event.accountId();
        this.currentBalance = event.initialBalance();
        this.currency = event.currency();
        this.status = event.status();
    }

    @EventSourcingHandler
    public void on(AccountActivatedEvent event) {
        this.status = event.status();
    }

    @EventSourcingHandler
    public void on(AccountCreditedEvent event) {
        this.currentBalance += event.amount();
    }

    @EventSourcingHandler
    public void on(AccountDebitedEvent event) {
        this.currentBalance -= event.amount();
    }

    @EventSourcingHandler
    public void on(AccountStatusUpdatedEvent event) {
        this.status = event.toStatus();
    }
}
