package ma.sdia.accounts.query.controllers;

import ma.sdia.accounts.query.dto.AccountStatementDTO;
import ma.sdia.accounts.query.entities.Account;
import ma.sdia.accounts.query.entities.AccountOperation;
import ma.sdia.accounts.query.queries.GetAccountStatementQuery;
import ma.sdia.accounts.query.queries.GetAllAccountsQuery;
import ma.sdia.accounts.query.queries.WatchAccountOperationsQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.queryhandling.SubscriptionQueryResult;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/query/accounts")
@CrossOrigin("*")
public class AccountQueryController {

    private final QueryGateway queryGateway;

    public AccountQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping("/all")
    public CompletableFuture<List<Account>> allAccounts() {
        return queryGateway.query(new GetAllAccountsQuery(), ResponseTypes.multipleInstancesOf(Account.class));
    }

    @GetMapping("/statement/{accountId}")
    public CompletableFuture<AccountStatementDTO> statement(@PathVariable String accountId) {
        return queryGateway.query(new GetAccountStatementQuery(accountId), ResponseTypes.instanceOf(AccountStatementDTO.class));
    }

    /**
     * Server-Sent Events : historique des opérations puis chaque nouvelle opération en temps réel.
     */
    @GetMapping(value = "/watch/{accountId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AccountOperation> watch(@PathVariable String accountId) {
        SubscriptionQueryResult<List<AccountOperation>, AccountOperation> result = queryGateway.subscriptionQuery(
                new WatchAccountOperationsQuery(accountId),
                ResponseTypes.multipleInstancesOf(AccountOperation.class),
                ResponseTypes.instanceOf(AccountOperation.class));
        return result.initialResult()
                .flatMapMany(Flux::fromIterable)
                .concatWith(result.updates())
                .doFinally(signal -> result.cancel());
    }

    /** Violation d'une règle métier (levée dans l'agrégat / le query handler) => HTTP 400 + message. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> exceptionHandler(Exception exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
