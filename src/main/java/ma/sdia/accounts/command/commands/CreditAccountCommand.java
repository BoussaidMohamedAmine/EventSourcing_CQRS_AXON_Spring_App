package ma.sdia.accounts.command.commands;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Getter @AllArgsConstructor @ToString
public class CreditAccountCommand {
    @TargetAggregateIdentifier
    private final String id;
    private final double amount;
}
