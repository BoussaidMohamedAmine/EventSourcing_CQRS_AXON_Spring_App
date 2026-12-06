package ma.sdia.accounts.commons.events;

import ma.sdia.accounts.commons.enums.AccountStatus;

public record AccountCreatedEvent(String accountId, double initialBalance, String currency, AccountStatus status) {
}
