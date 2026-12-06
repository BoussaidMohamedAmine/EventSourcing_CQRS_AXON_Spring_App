package ma.sdia.accounts.command.controllers;

import ma.sdia.accounts.command.commands.AddAccountCommand;
import ma.sdia.accounts.command.commands.CreditAccountCommand;
import ma.sdia.accounts.command.commands.DebitAccountCommand;
import ma.sdia.accounts.command.commands.UpdateAccountStatusCommand;
import ma.sdia.accounts.command.dto.AddAccountRequestDTO;
import ma.sdia.accounts.command.dto.CreditAccountRequestDTO;
import ma.sdia.accounts.command.dto.DebitAccountRequestDTO;
import ma.sdia.accounts.command.dto.UpdateAccountStatusRequestDTO;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/commands/accounts")
@CrossOrigin("*")
public class AccountCommandController {

    private final CommandGateway commandGateway;
    private final EventStore eventStore;

    public AccountCommandController(CommandGateway commandGateway, EventStore eventStore) {
        this.commandGateway = commandGateway;
        this.eventStore = eventStore;
    }

    /** Retourne l'identifiant du compte créé. */
    @PostMapping("/add")
    public CompletableFuture<String> addAccount(@RequestBody AddAccountRequestDTO request) {
        return commandGateway.send(new AddAccountCommand(
                UUID.randomUUID().toString(), request.initialBalance(), request.currency()));
    }

    @PostMapping("/credit")
    public CompletableFuture<Void> credit(@RequestBody CreditAccountRequestDTO request) {
        return commandGateway.send(new CreditAccountCommand(request.accountId(), request.amount()));
    }

    @PostMapping("/debit")
    public CompletableFuture<Void> debit(@RequestBody DebitAccountRequestDTO request) {
        return commandGateway.send(new DebitAccountCommand(request.accountId(), request.amount()));
    }

    @PutMapping("/status")
    public CompletableFuture<Void> updateStatus(@RequestBody UpdateAccountStatusRequestDTO request) {
        return commandGateway.send(new UpdateAccountStatusCommand(request.accountId(), request.status()));
    }

    /** Consultation brute de l'Event Store : la suite d'événements d'un agrégat. */
    @GetMapping("/events/{accountId}")
    public List<StoredEvent> events(@PathVariable String accountId) {
        return eventStore.readEvents(accountId).asStream()
                .map(m -> new StoredEvent(m.getSequenceNumber(), m.getPayloadType().getSimpleName(),
                        m.getTimestamp(), m.getPayload()))
                .toList();
    }

    public record StoredEvent(long sequence, String type, Instant timestamp, Object payload) {
    }

    /** Violation d'une règle métier (levée dans l'agrégat / le query handler) => HTTP 400 + message. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> exceptionHandler(Exception exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
