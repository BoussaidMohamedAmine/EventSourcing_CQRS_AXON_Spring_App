package ma.sdia.accounts.command.commands;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;
import ma.sdia.accounts.commons.enums.AccountStatus;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

@Getter @AllArgsConstructor @ToString
public class UpdateAccountStatusCommand {
    @TargetAggregateIdentifier
    private final String id;
    private final AccountStatus status;
}
