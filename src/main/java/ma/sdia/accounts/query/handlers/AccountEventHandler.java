package ma.sdia.accounts.query.handlers;

import lombok.extern.slf4j.Slf4j;
import ma.sdia.accounts.commons.enums.OperationType;
import ma.sdia.accounts.commons.events.*;
import ma.sdia.accounts.query.entities.Account;
import ma.sdia.accounts.query.entities.AccountOperation;
import ma.sdia.accounts.query.queries.WatchAccountOperationsQuery;
import ma.sdia.accounts.query.repositories.AccountOperationRepository;
import ma.sdia.accounts.query.repositories.AccountRepository;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.ResetHandler;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Projection : écoute les événements de l'Event Store et met à jour la base de lecture.
 * Axon exécute chaque handler dans une transaction (SpringTransactionManager).
 * Chaque nouvelle opération est poussée en temps réel aux abonnés (SSE) via QueryUpdateEmitter.
 */
@Component
@ProcessingGroup("accounts-projection")
@Slf4j
public class AccountEventHandler {

    private final AccountRepository accountRepository;
    private final AccountOperationRepository operationRepository;
    private final QueryUpdateEmitter queryUpdateEmitter;

    public AccountEventHandler(AccountRepository accountRepository,
                               AccountOperationRepository operationRepository,
                               QueryUpdateEmitter queryUpdateEmitter) {
        this.accountRepository = accountRepository;
        this.operationRepository = operationRepository;
        this.queryUpdateEmitter = queryUpdateEmitter;
    }

    @EventHandler
    public void on(AccountCreatedEvent event, @Timestamp Instant timestamp) {
        log.info("Projection AccountCreatedEvent {}", event.accountId());
        accountRepository.save(Account.builder()
                .id(event.accountId())
                .createdAt(timestamp)
                .balance(event.initialBalance())
                .currency(event.currency())
                .status(event.status())
                .build());
    }

    @EventHandler
    public void on(AccountActivatedEvent event) {
        log.info("Projection AccountActivatedEvent {}", event.accountId());
        Account account = load(event.accountId());
        account.setStatus(event.status());
        accountRepository.save(account);
    }

    @EventHandler
    public void on(AccountStatusUpdatedEvent event) {
        log.info("Projection AccountStatusUpdatedEvent {} : {} -> {}", event.accountId(), event.fromStatus(), event.toStatus());
        Account account = load(event.accountId());
        account.setStatus(event.toStatus());
        accountRepository.save(account);
    }

    @EventHandler
    public void on(AccountCreditedEvent event, @Timestamp Instant timestamp) {
        log.info("Projection AccountCreditedEvent {} : +{}", event.accountId(), event.amount());
        Account account = load(event.accountId());
        account.setBalance(account.getBalance() + event.amount());
        recordOperation(account, OperationType.CREDIT, event.amount(), timestamp);
    }

    @EventHandler
    public void on(AccountDebitedEvent event, @Timestamp Instant timestamp) {
        log.info("Projection AccountDebitedEvent {} : -{}", event.accountId(), event.amount());
        Account account = load(event.accountId());
        account.setBalance(account.getBalance() - event.amount());
        recordOperation(account, OperationType.DEBIT, event.amount(), timestamp);
    }

    /** Rejouer les événements (reset du token) => on vide d'abord la base de lecture. */
    @ResetHandler
    public void onReset() {
        operationRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    private void recordOperation(Account account, OperationType type, double amount, Instant timestamp) {
        accountRepository.save(account);
        AccountOperation operation = operationRepository.save(AccountOperation.builder()
                .date(timestamp)
                .type(type)
                .amount(amount)
                .account(account)
                .build());
        // Temps réel : notifier les abonnés de la subscription query de CE compte
        queryUpdateEmitter.emit(WatchAccountOperationsQuery.class,
                query -> query.getAccountId().equals(account.getId()),
                operation);
    }

    private Account load(String accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalStateException("Compte introuvable dans la base de lecture : " + accountId));
    }
}
