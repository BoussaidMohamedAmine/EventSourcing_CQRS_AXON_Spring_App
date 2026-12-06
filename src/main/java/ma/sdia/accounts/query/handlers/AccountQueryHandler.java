package ma.sdia.accounts.query.handlers;

import ma.sdia.accounts.query.dto.AccountStatementDTO;
import ma.sdia.accounts.query.entities.Account;
import ma.sdia.accounts.query.entities.AccountOperation;
import ma.sdia.accounts.query.queries.GetAccountStatementQuery;
import ma.sdia.accounts.query.queries.GetAllAccountsQuery;
import ma.sdia.accounts.query.queries.WatchAccountOperationsQuery;
import ma.sdia.accounts.query.repositories.AccountOperationRepository;
import ma.sdia.accounts.query.repositories.AccountRepository;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

/** Traite les requêtes de lecture à partir de la base projetée (jamais à partir de l'Event Store). */
@Component
public class AccountQueryHandler {

    private final AccountRepository accountRepository;
    private final AccountOperationRepository operationRepository;

    public AccountQueryHandler(AccountRepository accountRepository, AccountOperationRepository operationRepository) {
        this.accountRepository = accountRepository;
        this.operationRepository = operationRepository;
    }

    @QueryHandler
    public List<Account> on(GetAllAccountsQuery query) {
        return accountRepository.findAll();
    }

    @QueryHandler
    public AccountStatementDTO on(GetAccountStatementQuery query) {
        Account account = accountRepository.findById(query.getAccountId())
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable : " + query.getAccountId()));
        return new AccountStatementDTO(account, operationRepository.findByAccountIdOrderByDateAsc(query.getAccountId()));
    }

    /** Résultat initial de la subscription query : l'historique existant des opérations. */
    @QueryHandler
    public List<AccountOperation> on(WatchAccountOperationsQuery query) {
        return operationRepository.findByAccountIdOrderByDateAsc(query.getAccountId());
    }
}
